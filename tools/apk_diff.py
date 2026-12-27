#!/usr/bin/env -S uv run --script
# /// script
# requires-python = ">=3.10"
# dependencies = []
# ///
"""
Obfuscation-resilient semantic APK diff tool.

Aligns classes and methods across two R8/ProGuard-obfuscated Android APKs (or apktool
unpacked directories) using invariants that survive symbol/resource renaming:
  1. Automatic resource ID -> semantic string/layout resolution (via public.xml + R-class fields)
  2. Unobfuscated class anchors (Manifest components, kept packages/classes)
  3. IDF-weighted multi-view features: string literals, resolved resource strings, external
     Android/JDK/library API call signatures, external superclass/interfaces, generalized
     method/field type shapes, and non-resource integer/bitmask constants
  4. Iterative call-graph neighbor propagation for thin classes, adapters, and lambdas
  5. Method-level alignment & semantic delta extraction + call-graph feature clustering

Usage:
  uv run tools/apk_diff.py <old.apk|old_apktool_dir> <new.apk|new_apktool_dir>
      [--out report.md] [--json diff.json] [--inspect ClassName] [--top 60]
"""

from __future__ import annotations

import argparse
import collections
import hashlib
import json
import math
import os
import re
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET
from dataclasses import dataclass, field
from pathlib import Path
from typing import Dict, Iterable, List, Optional, Sequence, Set, Tuple

# Known third-party / framework packages excluded from app-level matching by default.
THIRD_PARTY_PREFIXES = (
    "Landroid/",
    "Landroidx/",
    "Ljava/",
    "Ljavax/",
    "Lkotlin/",
    "Lkotlinx/",
    "Lcom/google/",
    "Lcom/android/",
    "Lokhttp3/",
    "Lokio/",
    "Lorg/json/",
    "Lorg/intellij/",
    "Lorg/jetbrains/",
    "Lorg/apache/",
    "Lorg/xmlpull/",
    "Lorg/w3c/",
    "Lorg/xml/",
    "Lorg/ahocorasick/",
    "Lorg/simpleframework/",
    "Lautodispose2/",
    "Lio/reactivex/",
    "Ldalvik/",
    "Lsun/",
    "Ljunit/",
)

# Signatures identifying R8-repackaged third-party classes whose package names were flattened.
REPACKAGED_LIB_MARKERS = (
    "Lcom/google/android/gms/",
    "Lcom/google/firebase/",
    "Lcom/google/common/",
    "Lcom/google/protobuf/",
    "RxCachedThreadScheduler",
    "RxComputationThreadPool",
    "io.reactivex.",
    "androidx.transition.",
    "Please update the Kotlin standard library.",
    "Operation is not supported for read-only collection",
    "The collectionSupplier returned a null Collection.",
    "The mapper function returned a null value.",
    "Deferring to Google Analytics for Firebase",
    "Failed to connect to measurement client.",
    "select first_open_count from app2 where app_id=?",
)

FRAMEWORK_STRING_PREFIXES = (
    "abc_",
    "common_",
    "fcm_",
    "gcm_",
    "google_",
    "project_id",
    "default_web",
    "firebase_",
    "com.google",
    "androidx_",
    "m3_",
    "mtrl_",
    "material_",
    "call_notification",
    "status_bar",
    "search_menu_title",
)

RE_CLASS = re.compile(r"^\.class\s+.*?\s+(L[^;\s]+;)")
RE_SUPER = re.compile(r"^\.super\s+(L[^;\s]+;)")
RE_IFACE = re.compile(r"^\.implements\s+(L[^;\s]+;)")
RE_FIELD = re.compile(r"^\.field\s+([^\s=]+(?:\s+[^\s=]+)*?)\s+([^:\s]+):([^\s=]+)(?:\s*=\s*(.+))?$")
RE_METHOD = re.compile(r"^\.method\s+(.*?)\s+([^(\s]+)(\([^)]*\)\S+)")
RE_CONST_STRING = re.compile(r'const-string(?:/jumbo)?\s+\S+,\s+"((?:\\.|[^"\\])*)"')
RE_CONST_INT = re.compile(r"\bconst(?:/4|/16|/high16|-wide(?:/16|/32|/high16)?)?\s+\S+,\s+(-?0x[0-9a-fA-F]+L?)")
RE_INVOKE = re.compile(r"\binvoke-\S+\s+\{[^}]*\},\s+(L[^;\s]+;)->([^(\s]+)(\([^)]*\)\S+)")
RE_FIELD_OP = re.compile(r"\b[is](?:get|put)(?:-\S+)?\s+[^,]+,\s+(?:[^,]+,\s+)?(L[^;\s]+;)->([^:\s]+):(\S+)")
RE_NEW_INST = re.compile(r"\b(?:new-instance|check-cast|instance-of|const-class)\s+[^,]+,\s+(L[^;\s]+;)")
RE_TYPE_TOKEN = re.compile(r"\[*(?:L[^;]+;|[ZBCSIJFDV])")


def is_third_party(desc: str) -> bool:
    return desc.startswith(THIRD_PARTY_PREFIXES)


def is_obfuscated_class(desc: str) -> bool:
    """Heuristic: true if class descriptor looks R8/ProGuard-obfuscated."""
    if not desc.startswith("L") or not desc.endswith(";"):
        return True
    inner = desc[1:-1]
    parts = inner.split("/")
    # Default-package classes (e.g. Labc;, Lhv;, Ldc2;) are almost always R8 repackaged.
    if len(parts) == 1:
        return True
    # Short obfuscated package names like a0/, c8/, s6/
    if len(parts) == 2 and len(parts[0]) <= 2 and parts[0].isalnum():
        return True
    cls = parts[-1]
    base = cls.split("$")[0]
    if len(base) <= 2 and base.isalnum():
        return True
    # Lambda or numeric anonymous inner classes still depend on outer class
    return False


def is_exact_anchor(desc: str) -> bool:
    """True for stable, human-named non-anonymous classes (e.g. Lmark/via/Shell;)."""
    if is_obfuscated_class(desc):
        return False
    cls = desc[1:-1].split("/")[-1]
    if "$" in cls:
        # Keep named inner classes like ZipBackupManager$RestoreResult, skip numeric $1 / synthetic lambdas
        tail = cls.split("$", 1)[1]
        if tail.isdigit() or "ExternalSynthetic" in tail or tail.startswith("1"):
            return False
    return True


def unescape_smali_string(raw: str) -> str:
    try:
        return bytes(raw, "utf-8").decode("unicode_escape")
    except Exception:
        return raw


def generalize_type(t: str) -> str:
    arrays = ""
    while t.startswith("["):
        arrays += "["
        t = t[1:]
    if t.startswith("L"):
        return arrays + (t if is_third_party(t) else "LAPP;")
    return arrays + t


def generalize_proto(proto: str) -> str:
    # proto like (Landroid/content/Context;Lfoo/bar;I)Z
    if not proto.startswith("(") or ")" not in proto:
        return proto
    params_s, ret_s = proto[1:].split(")", 1)
    params = [generalize_type(m.group(0)) for m in RE_TYPE_TOKEN.finditer(params_s)]
    ret = generalize_type(ret_s)
    return f"({''.join(params)}){ret}"


def parse_int_literal(lit: str) -> Optional[int]:
    try:
        s = lit.rstrip("Ll")
        return int(s, 16)
    except ValueError:
        return None


@dataclass
class MethodInfo:
    name: str
    proto: str
    gen_proto: str
    access: str
    insn_count: int = 0
    strings: collections.Counter = field(default_factory=collections.Counter)
    res_strings: collections.Counter = field(default_factory=collections.Counter)
    ext_calls: collections.Counter = field(default_factory=collections.Counter)
    magic_ints: Set[int] = field(default_factory=set)
    app_callees: Set[str] = field(default_factory=set)

    def key(self) -> str:
        return f"{self.name}{self.proto}"


@dataclass
class ClassInfo:
    desc: str
    smali_path: str
    super_class: str = "Ljava/lang/Object;"
    interfaces: List[str] = field(default_factory=list)
    ext_super: str = ""
    ext_interfaces: Set[str] = field(default_factory=set)
    field_types: collections.Counter = field(default_factory=collections.Counter)
    strings: collections.Counter = field(default_factory=collections.Counter)
    res_strings: collections.Counter = field(default_factory=collections.Counter)
    res_ids: Set[int] = field(default_factory=set)
    ext_calls: collections.Counter = field(default_factory=collections.Counter)
    magic_ints: Set[int] = field(default_factory=set)
    type_shape: collections.Counter = field(default_factory=collections.Counter)
    app_callees: Set[str] = field(default_factory=set)
    app_callers: Set[str] = field(default_factory=set)
    methods: List[MethodInfo] = field(default_factory=list)
    total_insns: int = 0
    is_r_holder: bool = False
    is_repackaged_lib: bool = False


@dataclass
class ApkModel:
    root: Path
    version_name: str = ""
    package_name: str = ""
    res_id_to_info: Dict[int, Tuple[str, str]] = field(default_factory=dict)  # id -> (type, name)
    strings_en: Dict[str, str] = field(default_factory=dict)
    strings_zh: Dict[str, str] = field(default_factory=dict)
    r_field_to_res_id: Dict[Tuple[str, str], int] = field(default_factory=dict)
    classes: Dict[str, ClassInfo] = field(default_factory=dict)
    manifest_perms: Set[str] = field(default_factory=set)
    manifest_queries_pkgs: Set[str] = field(default_factory=set)
    manifest_queries_actions: Set[str] = field(default_factory=set)
    manifest_components: Dict[str, Dict[str, str]] = field(default_factory=dict)
    assets_hashes: Dict[str, Tuple[int, str]] = field(default_factory=dict)


def ensure_unpacked(target: Path, cache_root: Path) -> Path:
    if target.is_dir():
        return target
    if target.suffix.lower() != ".apk":
        raise ValueError(f"Unsupported input: {target}")
    h = hashlib.sha256(str(target.resolve()).encode() + str(target.stat().st_mtime_ns).encode()).hexdigest()[:12]
    out_dir = cache_root / f"{target.stem}-{h}"
    if (out_dir / "AndroidManifest.xml").exists():
        return out_dir
    out_dir.mkdir(parents=True, exist_ok=True)
    print(f"[apktool] unpacking {target} -> {out_dir}", file=sys.stderr)
    subprocess.run(["apktool", "d", "-f", "-o", str(out_dir), str(target)], check=True)
    return out_dir


def load_resources(apk: ApkModel) -> None:
    res_dir = apk.root / "res"
    pub = res_dir / "values" / "public.xml"
    if pub.exists():
        root = ET.parse(pub).getroot()
        for el in root.findall("public"):
            try:
                rid = int(el.attrib["id"], 16)
                apk.res_id_to_info[rid] = (el.attrib["type"], el.attrib["name"])
            except Exception:
                pass

    def parse_str_xml(p: Path) -> Dict[str, str]:
        if not p.exists():
            return {}
        root = ET.parse(p).getroot()
        out = {}
        for el in root.findall("string"):
            out[el.attrib["name"]] = "".join(el.itertext())
        return out

    apk.strings_en = parse_str_xml(res_dir / "values" / "strings.xml")
    apk.strings_zh = parse_str_xml(res_dir / "values-zh-rCN" / "strings.xml")


def load_manifest(apk: ApkModel) -> None:
    mf = apk.root / "AndroidManifest.xml"
    if not mf.exists():
        return
    root = ET.parse(mf).getroot()
    ns = "{http://schemas.android.com/apk/res/android}"
    apk.package_name = root.attrib.get("package", "")
    for el in root.findall("uses-permission"):
        name = el.attrib.get(ns + "name")
        if name:
            apk.manifest_perms.add(name)
    queries = root.find("queries")
    if queries is not None:
        for pkg in queries.findall("package"):
            n = pkg.attrib.get(ns + "name")
            if n:
                apk.manifest_queries_pkgs.add(n)
        for it in queries.findall("intent"):
            for act in it.findall("action"):
                n = act.attrib.get(ns + "name")
                if n:
                    apk.manifest_queries_actions.add(n)
    app = root.find("application")
    if app is not None:
        for tag in ("activity", "service", "receiver", "provider"):
            for el in app.findall(tag):
                name = el.attrib.get(ns + "name", "")
                if not name or name.startswith(("com.google.", "androidx.")):
                    continue
                attrs = {
                    k.replace(ns, ""): v
                    for k, v in el.attrib.items()
                    if k.replace(ns, "")
                    in ("supportsPictureInPicture", "exported", "launchMode", "windowSoftInputMode", "foregroundServiceType")
                }
                apk.manifest_components[f"{tag}:{name}"] = attrs


def load_assets(apk: ApkModel) -> None:
    assets_dir = apk.root / "assets"
    if not assets_dir.exists():
        return
    for p in assets_dir.rglob("*"):
        if p.is_file():
            rel = str(p.relative_to(assets_dir))
            if rel.startswith("dexopt/"):
                continue
            data = p.read_bytes()
            apk.assets_hashes[rel] = (len(data), hashlib.sha256(data).hexdigest()[:12])


def resolve_res_semantic(apk: ApkModel, rid: int) -> Optional[str]:
    info = apk.res_id_to_info.get(rid)
    if not info:
        return None
    rtype, rname = info
    if rtype == "string":
        if rname.startswith(FRAMEWORK_STRING_PREFIXES):
            return None
        val = apk.strings_en.get(rname)
        if val:
            return val
    return None


def load_smali_classes(apk: ApkModel, include_libs: bool = False) -> None:
    smali_dirs = sorted(p for p in apk.root.iterdir() if p.is_dir() and p.name.startswith("smali"))
    smali_files: List[Path] = []
    for sd in smali_dirs:
        for p in sd.rglob("*.smali"):
            smali_files.append(p)

    # Pass 1: discover static final R-resource ID holder fields across all classes
    # (e.g. .field public static x2:I = 0x7f1100xx)
    r_field_re = re.compile(r"^\.field\s+.*?\bstatic\b.*?\s+([^:\s]+):I\s*=\s*(0x7f[0-9a-fA-F]{6})\b")
    for p in smali_files:
        try:
            text = p.read_text(encoding="utf-8", errors="ignore")
        except Exception:
            continue
        m_cls = RE_CLASS.search(text)
        if not m_cls:
            continue
        cls_desc = m_cls.group(1)
        if is_third_party(cls_desc) and not include_libs:
            continue
        r_hits = 0
        for line in text.splitlines():
            if line.startswith(".field"):
                m = r_field_re.match(line)
                if m:
                    rid = int(m.group(2), 16)
                    if rid in apk.res_id_to_info:
                        apk.r_field_to_res_id[(cls_desc, m.group(1))] = rid
                        r_hits += 1
            elif line.startswith(".method"):
                break
        if r_hits >= 15:
            # Record as R-holder later
            pass

    # Pass 2: parse all app classes and methods
    for p in smali_files:
        try:
            text = p.read_text(encoding="utf-8", errors="ignore")
        except Exception:
            continue
        lines = text.splitlines()
        if not lines:
            continue
        m_cls = RE_CLASS.match(lines[0])
        if not m_cls:
            continue
        cls_desc = m_cls.group(1)
        if not include_libs and is_third_party(cls_desc):
            continue

        ci = ClassInfo(desc=cls_desc, smali_path=str(p))
        r_field_count = 0
        total_field_count = 0
        cur_method: Optional[MethodInfo] = None

        for line in lines[1:]:
            s = line.strip()
            if not s or s.startswith("#") or s.startswith(".line") or s.startswith(".locals") or s.startswith(".registers") or s.startswith(".param"):
                continue
            if cur_method is None:
                if s.startswith(".super "):
                    m = RE_SUPER.match(s)
                    if m:
                        ci.super_class = m.group(1)
                        if is_third_party(ci.super_class) and ci.super_class != "Ljava/lang/Object;":
                            ci.ext_super = ci.super_class
                elif s.startswith(".implements "):
                    m = RE_IFACE.match(s)
                    if m:
                        iface = m.group(1)
                        ci.interfaces.append(iface)
                        if is_third_party(iface):
                            ci.ext_interfaces.add(iface)
                elif s.startswith(".field "):
                    total_field_count += 1
                    m = RE_FIELD.match(s)
                    if m:
                        fname, ftype, fval = m.group(2), m.group(3), m.group(4)
                        if ftype == "I" and fval and (cls_desc, fname) in apk.r_field_to_res_id:
                            r_field_count += 1
                        else:
                            gt = generalize_type(ftype)
                            ci.field_types[gt] += 1
                            ci.type_shape[f"F:{gt}"] += 1
                elif s.startswith(".method "):
                    m = RE_METHOD.match(s)
                    if m:
                        access, mname, proto = m.group(1), m.group(2), m.group(3)
                        gp = generalize_proto(proto)
                        cur_method = MethodInfo(name=mname, proto=proto, gen_proto=gp, access=access)
                        ci.type_shape[f"M:{gp}"] += 1
            else:
                if s.startswith(".end method"):
                    ci.methods.append(cur_method)
                    ci.total_insns += cur_method.insn_count
                    cur_method = None
                    continue
                if s.startswith(".") or s.startswith(":"):
                    continue
                cur_method.insn_count += 1

                if "const-string" in s:
                    m = RE_CONST_STRING.search(s)
                    if m:
                        val = unescape_smali_string(m.group(1))
                        if val and len(val) >= 2:
                            # Keep hash/prefix for very long injected JS blobs while preserving uniqueness
                            token = val if len(val) <= 240 else f"{val[:160]}…[len={len(val)}]"
                            cur_method.strings[token] += 1
                            ci.strings[token] += 1
                elif s.startswith("invoke-"):
                    m = RE_INVOKE.search(s)
                    if m:
                        target_cls, target_name, target_proto = m.group(1), m.group(2), m.group(3)
                        if is_third_party(target_cls):
                            sig = f"{target_cls}->{target_name}{target_proto}"
                            cur_method.ext_calls[sig] += 1
                            ci.ext_calls[sig] += 1
                        elif target_cls != cls_desc:
                            cur_method.app_callees.add(target_cls)
                            ci.app_callees.add(target_cls)
                elif s.startswith(("sget", "iget", "sput", "iput")):
                    m = RE_FIELD_OP.search(s)
                    if m:
                        target_cls, target_name, target_type = m.group(1), m.group(2), m.group(3)
                        rid = apk.r_field_to_res_id.get((target_cls, target_name))
                        if rid is not None:
                            ci.res_ids.add(rid)
                            sem = resolve_res_semantic(apk, rid)
                            if sem:
                                cur_method.res_strings[sem] += 1
                                ci.res_strings[sem] += 1
                        elif is_third_party(target_cls):
                            sig = f"FLD:{target_cls}->{target_name}:{target_type}"
                            cur_method.ext_calls[sig] += 1
                            ci.ext_calls[sig] += 1
                        elif target_cls != cls_desc:
                            ci.app_callees.add(target_cls)
                elif s.startswith("const"):
                    m = RE_CONST_INT.search(s)
                    if m:
                        v = parse_int_literal(m.group(1))
                        if v is not None:
                            if 0x7F000000 <= v <= 0x7FFFFFFF and v in apk.res_id_to_info:
                                ci.res_ids.add(v)
                                sem = resolve_res_semantic(apk, v)
                                if sem:
                                    cur_method.res_strings[sem] += 1
                                    ci.res_strings[sem] += 1
                            elif abs(v) >= 256 and not (0x7F000000 <= v <= 0x7FFFFFFF):
                                cur_method.magic_ints.add(v)
                                ci.magic_ints.add(v)
                elif s.startswith(("new-instance", "check-cast", "instance-of", "const-class")):
                    m = RE_NEW_INST.search(s)
                    if m:
                        tcls = m.group(1)
                        if not is_third_party(tcls) and tcls != cls_desc:
                            ci.app_callees.add(tcls)

        if r_field_count >= 15 and total_field_count > 0 and r_field_count / total_field_count >= 0.7 and len(ci.methods) <= 2:
            ci.is_r_holder = True
        if is_obfuscated_class(cls_desc) and not ci.is_r_holder:
            # Detect R8-repackaged GMS/Firebase/RxJava/Kotlin-stdlib classes by content markers
            if (
                any(m in s for s in ci.strings for m in REPACKAGED_LIB_MARKERS)
                or any(
                    a.startswith(("Lcom/google/android/gms/", "FLD:Lcom/google/android/gms/", "Lcom/google/firebase/", "FLD:Lcom/google/firebase/"))
                    for a in ci.ext_calls
                )
            ):
                ci.is_repackaged_lib = True
        apk.classes[cls_desc] = ci

    # Propagate repackaged-lib flag one hop to tight helper/inner classes without app resources
    lib_seeds = {d for d, c in apk.classes.items() if c.is_repackaged_lib}
    if lib_seeds:
        for d, c in apk.classes.items():
            if c.is_r_holder or c.is_repackaged_lib or not is_obfuscated_class(d) or c.res_strings:
                continue
            outer = d.split("$")[0] + ";" if "$" in d else ""
            if outer in lib_seeds:
                c.is_repackaged_lib = True

    # Build reverse call graph (callers)
    for cls_desc, ci in apk.classes.items():
        if ci.is_r_holder or ci.is_repackaged_lib:
            continue
        for callee in list(ci.app_callees):
            target = apk.classes.get(callee)
            if target and not target.is_r_holder and not target.is_repackaged_lib:
                target.app_callers.add(cls_desc)
            else:
                ci.app_callees.discard(callee)


def build_idf(classes: Iterable[ClassInfo], getter) -> Dict[object, float]:
    df: collections.Counter = collections.Counter()
    n = 0
    for c in classes:
        if c.is_r_holder:
            continue
        n += 1
        feats = getter(c)
        for k in feats:
            df[k] += 1
    if n == 0:
        return {}
    return {k: math.log((n + 1.0) / (cnt + 1.0)) + 1.0 for k, cnt in df.items()}


def weighted_cosine(c1: collections.Counter, c2: collections.Counter, idf: Dict[object, float]) -> float:
    if not c1 or not c2:
        return 0.0
    common = set(c1.keys()) & set(c2.keys())
    if not common:
        return 0.0
    dot = 0.0
    for k in common:
        w = idf.get(k, 1.0)
        dot += (1.0 + math.log(c1[k])) * (1.0 + math.log(c2[k])) * w * w
    n1 = sum(((1.0 + math.log(v)) * idf.get(k, 1.0)) ** 2 for k, v in c1.items())
    n2 = sum(((1.0 + math.log(v)) * idf.get(k, 1.0)) ** 2 for k, v in c2.items())
    if n1 <= 0.0 or n2 <= 0.0:
        return 0.0
    return dot / math.sqrt(n1 * n2)


def weighted_set_jaccard(s1: Set, s2: Set, idf: Dict[object, float]) -> float:
    if not s1 or not s2:
        return 0.0
    inter = s1 & s2
    if not inter:
        return 0.0
    num = sum(idf.get(k, 1.0) for k in inter)
    den = sum(idf.get(k, 1.0) for k in (s1 | s2))
    return num / den if den > 0 else 0.0


def match_classes(
    old_apk: ApkModel,
    new_apk: ApkModel,
) -> Tuple[Dict[str, Tuple[str, float, str]], Set[str], Set[str]]:
    """
    Returns:
      matches: old_desc -> (new_desc, confidence, stage)
      unmatched_old: set of old_desc
      unmatched_new: set of new_desc
    """
    old_pool = {k: v for k, v in old_apk.classes.items() if not v.is_r_holder and not v.is_repackaged_lib}
    new_pool = {k: v for k, v in new_apk.classes.items() if not v.is_r_holder and not v.is_repackaged_lib}

    all_classes = list(old_pool.values()) + list(new_pool.values())
    idf_str = build_idf(all_classes, lambda c: c.strings.keys())
    idf_res = build_idf(all_classes, lambda c: c.res_strings.keys())
    idf_ext = build_idf(all_classes, lambda c: c.ext_calls.keys())
    idf_shape = build_idf(all_classes, lambda c: c.type_shape.keys())
    idf_magic = build_idf(all_classes, lambda c: c.magic_ints)

    matches: Dict[str, Tuple[str, float, str]] = {}
    matched_old: Set[str] = set()
    matched_new: Set[str] = set()

    # Stage 1: Exact unobfuscated class name anchors
    for desc in sorted(old_pool.keys()):
        if desc in new_pool and is_exact_anchor(desc):
            matches[desc] = (desc, 1.0, "exact-name")
            matched_old.add(desc)
            matched_new.add(desc)

    # Inverted index over high-signal features to avoid O(N*M) full scan
    def build_inverted(pool: Dict[str, ClassInfo]) -> Dict[str, Set[str]]:
        inv: Dict[str, Set[str]] = collections.defaultdict(set)
        for desc, ci in pool.items():
            for k in ci.strings:
                if idf_str.get(k, 0.0) >= 2.2:
                    inv[f"S:{k}"].add(desc)
            for k in ci.res_strings:
                if idf_res.get(k, 0.0) >= 1.8:
                    inv[f"R:{k}"].add(desc)
            for k in ci.ext_calls:
                if idf_ext.get(k, 0.0) >= 2.8:
                    inv[f"E:{k}"].add(desc)
            for k in ci.magic_ints:
                if idf_magic.get(k, 0.0) >= 2.5:
                    inv[f"M:{k}"].add(desc)
            if ci.ext_super:
                inv[f"P:{ci.ext_super}"].add(desc)
            for iface in ci.ext_interfaces:
                inv[f"I:{iface}"].add(desc)
        # Drop overly common buckets (> 80 classes)
        return {k: v for k, v in inv.items() if len(v) <= 80}

    def feature_similarity(a: ClassInfo, b: ClassInfo) -> float:
        # Hard penalty for mismatched concrete Android base classes (e.g. Service vs Dialog)
        if a.ext_super and b.ext_super and a.ext_super != b.ext_super:
            return 0.0
        parts: List[Tuple[float, float]] = []
        if a.strings or b.strings:
            parts.append((0.34, weighted_cosine(a.strings, b.strings, idf_str)))
        if a.res_strings or b.res_strings:
            parts.append((0.26, weighted_cosine(a.res_strings, b.res_strings, idf_res)))
        if a.ext_calls or b.ext_calls:
            parts.append((0.26, weighted_cosine(a.ext_calls, b.ext_calls, idf_ext)))
        if a.magic_ints or b.magic_ints:
            parts.append((0.06, weighted_set_jaccard(a.magic_ints, b.magic_ints, idf_magic)))
        if a.type_shape or b.type_shape:
            parts.append((0.08, weighted_cosine(a.type_shape, b.type_shape, idf_shape)))
        if not parts:
            return 0.0
        total_w = sum(w for w, _ in parts)
        score = sum(w * v for w, v in parts) / total_w
        # Slight bonus for matching external superclass/interfaces
        if a.ext_super and a.ext_super == b.ext_super:
            score = min(1.0, score + 0.05)
        if a.ext_interfaces and a.ext_interfaces == b.ext_interfaces:
            score = min(1.0, score + 0.04)
        # Size-ratio sanity damping to prevent tiny helper matching huge controller
        max_ins = max(a.total_insns, b.total_insns, 1)
        min_ins = min(a.total_insns, b.total_insns, 1)
        if max_ins > 200 and (min_ins / max_ins) < 0.15:
            score *= 0.65
        return score

    # Stage 2: Feature-based mutual greedy matching (strong -> medium thresholds)
    inv_new = build_inverted({k: v for k, v in new_pool.items() if k not in matched_new})

    def run_feature_round(min_threshold: float, stage_label: str) -> int:
        candidates: List[Tuple[float, str, str]] = []
        for old_d, a in old_pool.items():
            if old_d in matched_old:
                continue
            cand_counts: collections.Counter = collections.Counter()
            for k in a.strings:
                for nd in inv_new.get(f"S:{k}", ()):
                    if nd not in matched_new:
                        cand_counts[nd] += 3
            for k in a.res_strings:
                for nd in inv_new.get(f"R:{k}", ()):
                    if nd not in matched_new:
                        cand_counts[nd] += 3
            for k in a.ext_calls:
                for nd in inv_new.get(f"E:{k}", ()):
                    if nd not in matched_new:
                        cand_counts[nd] += 2
            for k in a.magic_ints:
                for nd in inv_new.get(f"M:{k}", ()):
                    if nd not in matched_new:
                        cand_counts[nd] += 1
            if a.ext_super:
                for nd in inv_new.get(f"P:{a.ext_super}", ()):
                    if nd not in matched_new:
                        cand_counts[nd] += 1
            for nd, _ in cand_counts.most_common(12):
                sc = feature_similarity(a, new_pool[nd])
                if sc >= min_threshold:
                    candidates.append((sc, old_d, nd))
        candidates.sort(key=lambda x: x[0], reverse=True)
        added = 0
        for sc, od, nd in candidates:
            if od in matched_old or nd in matched_new:
                continue
            matches[od] = (nd, round(sc, 4), stage_label)
            matched_old.add(od)
            matched_new.add(nd)
            added += 1
        return added

    run_feature_round(0.72, "feature-high")
    run_feature_round(0.55, "feature-med")

    # Stage 3: Iterative call-graph neighbor propagation (handles thin classes, lambdas, helpers)
    for rnd in range(1, 4):
        old_to_new = {od: nd for od, (nd, _, _) in matches.items()}
        # Build neighbor index on unmatched new classes using already-matched anchors
        new_by_anchor: Dict[str, Set[str]] = collections.defaultdict(set)
        for nd, b in new_pool.items():
            if nd in matched_new:
                continue
            for anc in b.app_callers:
                if anc in matched_new:
                    new_by_anchor[f"C:{anc}"].add(nd)
            for anc in b.app_callees:
                if anc in matched_new:
                    new_by_anchor[f"T:{anc}"].add(nd)

        candidates: List[Tuple[float, str, str]] = []
        for od, a in old_pool.items():
            if od in matched_old:
                continue
            mapped_callers = {old_to_new[x] for x in a.app_callers if x in old_to_new}
            mapped_callees = {old_to_new[x] for x in a.app_callees if x in old_to_new}
            if not mapped_callers and not mapped_callees:
                continue
            cand_new: Set[str] = set()
            for anc in mapped_callers:
                cand_new.update(new_by_anchor.get(f"C:{anc}", ()))
            for anc in mapped_callees:
                cand_new.update(new_by_anchor.get(f"T:{anc}", ()))
            for nd in cand_new:
                if nd in matched_new:
                    continue
                b = new_pool[nd]
                if a.ext_super and b.ext_super and a.ext_super != b.ext_super:
                    continue
                b_callers = {x for x in b.app_callers if x in matched_new}
                b_callees = {x for x in b.app_callees if x in matched_new}
                u_callers = mapped_callers | b_callers
                u_callees = mapped_callees | b_callees
                j_callers = len(mapped_callers & b_callers) / len(u_callers) if u_callers else 0.0
                j_callees = len(mapped_callees & b_callees) / len(u_callees) if u_callees else 0.0
                graph_sc = (
                    (0.55 * j_callers + 0.45 * j_callees)
                    if (u_callers and u_callees)
                    else (j_callers if u_callers else j_callees)
                )
                feat_sc = feature_similarity(a, b)
                # Combine graph context + feature shape; require non-trivial structural agreement
                combined = 0.55 * graph_sc + 0.45 * feat_sc
                if combined >= 0.54 and (feat_sc >= 0.30 or graph_sc >= 0.75):
                    candidates.append((combined, od, nd))

        candidates.sort(key=lambda x: x[0], reverse=True)
        added = 0
        for sc, od, nd in candidates:
            if od in matched_old or nd in matched_new:
                continue
            matches[od] = (nd, round(sc, 4), f"graph-r{rnd}")
            matched_old.add(od)
            matched_new.add(nd)
            added += 1
        if added == 0:
            break

    unmatched_old = set(old_pool.keys()) - matched_old
    unmatched_new = set(new_pool.keys()) - matched_new
    return matches, unmatched_old, unmatched_new


def cluster_unmatched(apk: ApkModel, descs: Set[str]) -> List[List[str]]:
    """
    Groups unmatched classes into weakly connected feature clusters, suppressing high-degree
    utility hubs (degree > 12) so unrelated features do not collapse into one giant component.
    """
    raw_adj: Dict[str, Set[str]] = {d: set() for d in descs}
    for d in descs:
        ci = apk.classes[d]
        for nb in (ci.app_callees | ci.app_callers) & descs:
            raw_adj[d].add(nb)
            raw_adj[nb].add(d)
    hubs = {d for d, nbs in raw_adj.items() if len(nbs) > 12}
    adj: Dict[str, Set[str]] = {
        d: (set() if d in hubs else (nbs - hubs))
        for d, nbs in raw_adj.items()
    }
    visited: Set[str] = set()
    clusters: List[List[str]] = []
    for d in sorted(descs):
        if d in visited:
            continue
        comp: List[str] = []
        q = collections.deque([d])
        visited.add(d)
        while q:
            cur = q.popleft()
            comp.append(cur)
            for nb in adj[cur]:
                if nb not in visited:
                    visited.add(nb)
                    q.append(nb)
        comp.sort(key=lambda x: (is_obfuscated_class(x), -apk.classes[x].total_insns, x))
        clusters.append(comp)
    clusters.sort(key=lambda c: (-sum(apk.classes[x].total_insns for x in c), -len(c)))
    return clusters


def normalize_api_sig(sig: str) -> Optional[str]:
    """Normalizes SDK/AndroidX version drift (e.g. BaseBundle vs Bundle, obfuscated AndroidX methods)."""
    # Normalize BaseBundle <-> Bundle method owner drift across compileSdk versions
    sig = sig.replace("Landroid/os/BaseBundle;->", "Landroid/os/Bundle;->")
    # Skip obfuscated AndroidX member names (e.g. Fragment.F(), Fragment.U0(I), RecyclerView$Adapter.p(II))
    if sig.startswith(("Landroidx/", "FLD:Landroidx/")):
        arrow = sig.find("->")
        if arrow > 0:
            member = sig[arrow + 2 :].split("(")[0].split(":")[0]
            if len(member) <= 2 or (len(member) <= 3 and any(ch.isdigit() for ch in member)):
                return None
    noisy_api = (
        "Ljava/lang/StringBuilder;->",
        "Ljava/lang/Object;-><init>",
        "Ljava/lang/Object;->getClass",
        "Ljava/util/Iterator;->",
        "Lkotlin/jvm/internal/",
        "Ljava/lang/Integer;->valueOf",
        "Ljava/lang/Boolean;->valueOf",
    )
    if sig.startswith(noisy_api):
        return None
    return sig


def compute_class_delta(a: ClassInfo, b: ClassInfo) -> Dict:
    added_res = sorted(set(b.res_strings.keys()) - set(a.res_strings.keys()))
    removed_res = sorted(set(a.res_strings.keys()) - set(b.res_strings.keys()))
    added_str = sorted(set(b.strings.keys()) - set(a.strings.keys()))
    removed_str = sorted(set(a.strings.keys()) - set(b.strings.keys()))
    norm_a_api = {x for k in a.ext_calls if (x := normalize_api_sig(k)) is not None}
    norm_b_api = {x for k in b.ext_calls if (x := normalize_api_sig(k)) is not None}
    sig_added_api = sorted(norm_b_api - norm_a_api)
    sig_removed_api = sorted(norm_a_api - norm_b_api)
    added_magic = sorted(b.magic_ints - a.magic_ints)
    removed_magic = sorted(a.magic_ints - b.magic_ints)

    def meaningful_str(s: str) -> bool:
        if s.startswith("r8-map-id-"):
            return False
        if len(s.strip()) <= 1:
            return False
        return True

    added_str = [s for s in added_str if meaningful_str(s)]
    removed_str = [s for s in removed_str if meaningful_str(s)]

    insn_delta = b.total_insns - a.total_insns
    impact = (
        len(added_res) * 5
        + len(removed_res) * 3
        + len(added_str) * 3
        + len(removed_str) * 2
        + len(sig_added_api) * 2
        + len(sig_removed_api) * 1.5
        + (abs(insn_delta) / 150.0)
    )
    return {
        "old": a.desc,
        "new": b.desc,
        "old_insns": a.total_insns,
        "new_insns": b.total_insns,
        "insn_delta": insn_delta,
        "old_methods": len(a.methods),
        "new_methods": len(b.methods),
        "added_res": added_res,
        "removed_res": removed_res,
        "added_str": added_str,
        "removed_str": removed_str,
        "added_api": sig_added_api,
        "removed_api": sig_removed_api,
        "added_magic": added_magic,
        "removed_magic": removed_magic,
        "impact": round(impact, 2),
    }


def diff_methods(a: ClassInfo, b: ClassInfo) -> Dict:
    """Method-level alignment inside a matched class pair."""
    def m_score(m1: MethodInfo, m2: MethodInfo) -> float:
        parts = []
        if m1.gen_proto == m2.gen_proto:
            parts.append((0.20, 1.0))
        else:
            parts.append((0.20, 0.0))
        if m1.strings or m2.strings:
            s1, s2 = set(m1.strings), set(m2.strings)
            parts.append((0.30, len(s1 & s2) / len(s1 | s2)))
        if m1.res_strings or m2.res_strings:
            r1, r2 = set(m1.res_strings), set(m2.res_strings)
            parts.append((0.25, len(r1 & r2) / len(r1 | r2)))
        if m1.ext_calls or m2.ext_calls:
            e1, e2 = set(m1.ext_calls), set(m2.ext_calls)
            parts.append((0.25, len(e1 & e2) / len(e1 | e2)))
        tw = sum(w for w, _ in parts)
        return sum(w * v for w, v in parts) / tw if tw > 0 else 0.0

    used_a: Set[int] = set()
    used_b: Set[int] = set()
    pairs: List[Tuple[int, int, float]] = []

    # Exact non-obfuscated method names first (e.g. <init>, onCreate, shouldOverrideUrlLoading)
    for i, m1 in enumerate(a.methods):
        if len(m1.name) > 2:
            for j, m2 in enumerate(b.methods):
                if j not in used_b and m1.name == m2.name and m1.gen_proto == m2.gen_proto:
                    pairs.append((i, j, 1.0))
                    used_a.add(i)
                    used_b.add(j)
                    break

    cands = []
    for i, m1 in enumerate(a.methods):
        if i in used_a:
            continue
        for j, m2 in enumerate(b.methods):
            if j in used_b:
                continue
            sc = m_score(m1, m2)
            if sc >= 0.45:
                cands.append((sc, i, j))
    cands.sort(reverse=True)
    for sc, i, j in cands:
        if i in used_a or j in used_b:
            continue
        pairs.append((i, j, round(sc, 3)))
        used_a.add(i)
        used_b.add(j)

    modified = []
    for i, j, sc in pairs:
        m1, m2 = a.methods[i], b.methods[j]
        add_s = sorted(set(m2.strings) - set(m1.strings))
        rem_s = sorted(set(m1.strings) - set(m2.strings))
        add_r = sorted(set(m2.res_strings) - set(m1.res_strings))
        rem_r = sorted(set(m1.res_strings) - set(m2.res_strings))
        add_e = sorted(set(m2.ext_calls) - set(m1.ext_calls))
        rem_e = sorted(set(m1.ext_calls) - set(m2.ext_calls))
        if add_s or rem_s or add_r or rem_r or add_e or rem_e or abs(m2.insn_count - m1.insn_count) >= 15:
            modified.append({
                "old": m1.key(),
                "new": m2.key(),
                "score": sc,
                "insns": f"{m1.insn_count} -> {m2.insn_count}",
                "added_res": add_r,
                "removed_res": rem_r,
                "added_str": add_s[:10],
                "removed_str": rem_s[:10],
                "added_api": add_e[:12],
                "removed_api": rem_e[:12],
            })

    added_methods = [
        {
            "method": b.methods[j].key(),
            "insns": b.methods[j].insn_count,
            "res": sorted(b.methods[j].res_strings)[:6],
            "str": sorted(b.methods[j].strings)[:6],
            "api": sorted(b.methods[j].ext_calls)[:8],
        }
        for j in range(len(b.methods))
        if j not in used_b and b.methods[j].insn_count >= 5
    ]
    removed_methods = [
        {
            "method": a.methods[i].key(),
            "insns": a.methods[i].insn_count,
            "res": sorted(a.methods[i].res_strings)[:6],
            "str": sorted(a.methods[i].strings)[:6],
        }
        for i in range(len(a.methods))
        if i not in used_a and a.methods[i].insn_count >= 5
    ]
    return {"modified": modified, "added": added_methods, "removed": removed_methods}


def render_markdown(
    old_apk: ApkModel,
    new_apk: ApkModel,
    matches: Dict[str, Tuple[str, float, str]],
    unmatched_old: Set[str],
    unmatched_new: Set[str],
    deltas: List[Dict],
    new_clusters: List[List[str]],
    removed_clusters: List[List[str]],
    top_n: int,
) -> str:
    lines: List[str] = []
    stage_counts = collections.Counter(st for _, _, st in matches.values())
    changed = [d for d in deltas if d["impact"] >= 4.0]

    lines.append(f"# Obfuscation-Resilient APK Semantic Diff")
    lines.append("")
    lines.append(f"- **Old**: `{old_apk.root}` (`{old_apk.package_name}`, {len(old_apk.classes)} app classes)")
    lines.append(f"- **New**: `{new_apk.root}` (`{new_apk.package_name}`, {len(new_apk.classes)} app classes)")
    lines.append(f"- **Matched classes**: {len(matches)} ({dict(stage_counts)})")
    lines.append(f"- **Semantically modified classes (impact >= 4)**: {len(changed)}")
    lines.append(f"- **New unmatched classes**: {len(unmatched_new)} across {len(new_clusters)} clusters")
    lines.append(f"- **Removed unmatched classes**: {len(unmatched_old)} across {len(removed_clusters)} clusters")
    lines.append("")

    # Manifest diff
    lines.append("## 1. AndroidManifest & Assets Diff")
    add_p = sorted(new_apk.manifest_perms - old_apk.manifest_perms)
    rem_p = sorted(old_apk.manifest_perms - new_apk.manifest_perms)
    add_q = sorted(new_apk.manifest_queries_pkgs - old_apk.manifest_queries_pkgs)
    add_qa = sorted(new_apk.manifest_queries_actions - old_apk.manifest_queries_actions)
    if add_p:
        lines.append(f"- **Added permissions**: {', '.join(f'`{x}`' for x in add_p)}")
    if rem_p:
        lines.append(f"- **Removed permissions**: {', '.join(f'`{x}`' for x in rem_p)}")
    if add_q:
        lines.append(f"- **Added `<queries>` packages**: {', '.join(f'`{x}`' for x in add_q)}")
    if add_qa:
        lines.append(f"- **Added `<queries>` actions**: {', '.join(f'`{x}`' for x in add_qa)}")
    for comp in sorted(set(old_apk.manifest_components) | set(new_apk.manifest_components)):
        oa = old_apk.manifest_components.get(comp)
        na = new_apk.manifest_components.get(comp)
        if oa != na:
            lines.append(f"- **Component `{comp}`**: `{oa}` -> `{na}`")
    for rel in sorted(set(old_apk.assets_hashes) | set(new_apk.assets_hashes)):
        oa = old_apk.assets_hashes.get(rel)
        na = new_apk.assets_hashes.get(rel)
        if oa != na:
            lines.append(f"- **Asset `{rel}`**: `{oa}` -> `{na}`")
    lines.append("")

    # Top new feature clusters
    lines.append(f"## 2. New Feature Clusters in New APK (Top {min(len(new_clusters), 25)})")
    for idx, comp in enumerate(new_clusters[:25], 1):
        insns = sum(new_apk.classes[c].total_insns for c in comp)
        if insns < 25 and len(comp) == 1:
            continue
        res_set = sorted({r for c in comp for r in new_apk.classes[c].res_strings})[:8]
        str_set = sorted({s for c in comp for s in new_apk.classes[c].strings if not s.startswith("r8-map-id-") and len(s) >= 4})[:8]
        api_set = sorted({a for c in comp for a in new_apk.classes[c].ext_calls if a.startswith(("Landroid/", "Landroidx/", "Ljavax/net/ssl/"))})[:6]
        named = [c for c in comp if not is_obfuscated_class(c)]
        head = ", ".join(f"`{c}`" for c in (named[:4] if named else comp[:4]))
        lines.append(f"### New Cluster #{idx} ({len(comp)} classes, {insns} insns): {head}")
        if res_set:
            lines.append(f"- **Resources**: {res_set}")
        if str_set:
            lines.append(f"- **Strings**: {str_set}")
        if api_set:
            lines.append(f"- **Key APIs**: {api_set}")
        lines.append("")

    # Top modified matched classes
    lines.append(f"## 3. Top Modified Matched Classes (Top {min(len(changed), top_n)})")
    for d in changed[:top_n]:
        _, conf, stage = matches[d["old"]]
        lines.append(
            f"### `{d['old']}` -> `{d['new']}` (conf={conf}, {stage}, impact={d['impact']}, insns={d['old_insns']}->{d['new_insns']})"
        )
        if d["added_res"]:
            lines.append(f"- **+Res**: {d['added_res'][:10]}")
        if d["removed_res"]:
            lines.append(f"- **-Res**: {d['removed_res'][:8]}")
        if d["added_str"]:
            lines.append(f"- **+Str**: {d['added_str'][:8]}")
        if d["removed_str"]:
            lines.append(f"- **-Str**: {d['removed_str'][:6]}")
        if d["added_api"]:
            lines.append(f"- **+API**: {d['added_api'][:10]}")
        if d["removed_api"]:
            lines.append(f"- **-API**: {d['removed_api'][:6]}")
        lines.append("")

    # Top removed clusters
    lines.append(f"## 4. Removed Feature Clusters from Old APK (Top {min(len(removed_clusters), 15)})")
    for idx, comp in enumerate(removed_clusters[:15], 1):
        insns = sum(old_apk.classes[c].total_insns for c in comp)
        if insns < 40 and len(comp) == 1:
            continue
        res_set = sorted({r for c in comp for r in old_apk.classes[c].res_strings})[:6]
        str_set = sorted({s for c in comp for s in old_apk.classes[c].strings if not s.startswith("r8-map-id-") and len(s) >= 4})[:6]
        head = ", ".join(f"`{c}`" for c in comp[:4])
        lines.append(f"- **Removed Cluster #{idx}** ({len(comp)} classes, {insns} insns): {head} | Res={res_set} | Str={str_set}")
    lines.append("")
    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser(description="Obfuscation-resilient semantic APK diff tool")
    parser.add_argument("old_target", help="Old APK file or apktool directory")
    parser.add_argument("new_target", help="New APK file or apktool directory")
    parser.add_argument("--out", help="Write Markdown report to path")
    parser.add_argument("--json", help="Write full JSON diff & mapping to path")
    parser.add_argument("--inspect", help="Print method-level semantic diff for a class descriptor/substring")
    parser.add_argument("--top", type=int, default=45, help="Number of top modified classes to display")
    parser.add_argument("--include-libs", action="store_true", help="Include third-party library classes")
    args = parser.parse_args()

    t0 = time.time()
    cache_root = Path(tempfile.gettempdir()) / "apk_diff_cache"
    old_dir = ensure_unpacked(Path(args.old_target), cache_root)
    new_dir = ensure_unpacked(Path(args.new_target), cache_root)

    old_apk = ApkModel(root=old_dir)
    new_apk = ApkModel(root=new_dir)
    for apk in (old_apk, new_apk):
        load_resources(apk)
        load_manifest(apk)
        load_assets(apk)
        load_smali_classes(apk, include_libs=args.include_libs)

    matches, unmatched_old, unmatched_new = match_classes(old_apk, new_apk)

    deltas = [
        compute_class_delta(old_apk.classes[od], new_apk.classes[nd])
        for od, (nd, _, _) in matches.items()
    ]
    deltas.sort(key=lambda d: d["impact"], reverse=True)

    new_clusters = cluster_unmatched(new_apk, unmatched_new)
    removed_clusters = cluster_unmatched(old_apk, unmatched_old)

    elapsed = time.time() - t0
    print(
        f"[apk_diff] done in {elapsed:.2f}s | old={len(old_apk.classes)} new={len(new_apk.classes)} "
        f"matched={len(matches)} modified(>=4)={sum(1 for d in deltas if d['impact'] >= 4.0)} "
        f"new_unmatched={len(unmatched_new)} old_unmatched={len(unmatched_old)}",
        file=sys.stderr,
    )

    if args.inspect:
        q = args.inspect
        found = [
            (od, nd, conf, stage)
            for od, (nd, conf, stage) in matches.items()
            if q in od or q in nd
        ]
        if not found:
            print(f"No matched class found containing {q!r}")
            return 1
        for od, nd, conf, stage in found[:5]:
            print(f"=== {od} -> {nd} (conf={conf}, {stage}) ===")
            md = diff_methods(old_apk.classes[od], new_apk.classes[nd])
            print(json.dumps(md, indent=2, ensure_ascii=False))
        return 0

    md = render_markdown(
        old_apk, new_apk, matches, unmatched_old, unmatched_new, deltas, new_clusters, removed_clusters, args.top
    )
    if args.out:
        Path(args.out).write_text(md, encoding="utf-8")
        print(f"[apk_diff] wrote markdown report -> {args.out}", file=sys.stderr)
    else:
        print(md)

    if args.json:
        payload = {
            "summary": {
                "old_classes": len(old_apk.classes),
                "new_classes": len(new_apk.classes),
                "matched": len(matches),
                "unmatched_old": len(unmatched_old),
                "unmatched_new": len(unmatched_new),
            },
            "matches": {od: {"new": nd, "conf": c, "stage": st} for od, (nd, c, st) in matches.items()},
            "deltas": deltas,
            "new_clusters": new_clusters,
            "removed_clusters": removed_clusters,
        }
        Path(args.json).write_text(json.dumps(payload, indent=2, ensure_ascii=False), encoding="utf-8")
        print(f"[apk_diff] wrote json -> {args.json}", file=sys.stderr)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
