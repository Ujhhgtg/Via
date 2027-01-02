(() => {
    const store = window.chrome?.webstorePrivate;
    if (location.origin !== 'https://chromewebstore.google.com' || window.top !== window ||
        !store?.beginInstallWithManifest3 || !store.completeInstall || !store.getExtensionStatus ||
        !/Android|Mobile/.test(navigator.userAgent) || window.__viaStoreInstalled) return;
    window.__viaStoreInstalled = true;

    const lang = document.documentElement.lang.toLowerCase();
    const [add, remove, installed, failed] = lang.startsWith('zh')
        ? (/tw|hk|hant/.test(lang)
            ? ['加到 Chrome', '從 Chrome 移除', '已安裝', '安裝失敗']
            : ['添加至 Chrome', '从 Chrome 移除', '已安装', '安装失败'])
        : ['Add to Chrome', 'Remove from Chrome', 'Installed', 'Installation failed'];
    const itemId = () => location.pathname.match(/^\/detail\/(?:[^/]+\/)?([a-p]{32})\/?$/)?.[1];

    // The detail response also contains recommendations. Only use the primary
    // item's metadata, and let Chromium check the manifest against the CRX.
    function readItem(scripts, id) {
        for (const text of scripts) {
            if (!text.includes(id) || !text.includes('manifest_version')) continue;
            const data = text.match(/AF_initDataCallback\(\{.*?data:\s*(\[.*\]),\s*sideChannel:/s);
            if (!data) continue;
            let item;
            try {
                [item] = JSON.parse(data[1]);
            } catch {
                continue;
            }
            if (!Array.isArray(item) || item[0] !== id) continue;
            const manifest = item.find(value => typeof value === 'string' &&
                /^\s*\{/.test(value) && value.includes('"manifest_version"'));
            if (manifest && JSON.parse(manifest).manifest_version) {
                return {id, manifest, localizedName: item[2]};
            }
        }
    }

    async function getItem(id) {
        const item = readItem(Array.from(document.scripts, s => s.textContent), id);
        if (item) return item;
        // Client-side navigation may leave the previous document's initial data.
        const response = await fetch(location.href, {mode: 'same-origin'});
        if (!response.ok) throw new Error(failed);
        const html = await response.text();
        return readItem(Array.from(html.matchAll(/<script\b[^>]*>(.*?)<\/script>/gs), m => m[1]), id);
    }

    function render(state) {
        const label = state.button.querySelector('[jsname="V67aGc"]');
        if (!label || !state.ready) return;
        let text = add;
        if (state.installed) text = chrome.management?.uninstall ? remove : installed;
        if (state.busy) text = '…';
        if (state.error) text = failed;
        if (label.textContent !== text) label.textContent = text;
    }

    let current;
    function update() {
        const id = itemId();
        if (!id) {
            current = null;
            return;
        }
        if (current?.id === id && current.button.isConnected && current.button.checkVisibility()) {
            render(current);
            return;
        }
        const buttons = document.querySelectorAll('[jscontroller="OIBBme"] button');
        const original = Array.from(buttons).find(button => button.checkVisibility());
        if (!original) return;
        const state = {id, button: original};
        current = state;
        store.getExtensionStatus(id, status => {
            if (chrome.runtime.lastError || current !== state || itemId() !== id) return;
            state.installed = ['enabled', 'disabled', 'terminated', 'corrupted'].includes(status);
            state.ready = status === 'installable' || state.installed;
            render(state);
        });
    }

    document.addEventListener('click', async event => {
        const state = current;
        if (!state?.ready || !state.button.contains(event.target) || state.id !== itemId()) return;
        event.preventDefault();
        event.stopImmediatePropagation();
        if (!event.isTrusted || state.busy) return;
        if (state.installed && !chrome.management?.uninstall) return;
        const {id} = state;
        state.error = false;
        state.busy = true;
        function done(error, cancelled = false) {
            state.busy = false;
            if (current !== state) return;
            if (!error && !cancelled) state.installed = !state.installed;
            state.error = error && !cancelled;
            render(state);
        }
        if (state.installed) {
            chrome.management.uninstall(id, {showConfirmDialog: true}, () => {
                const error = chrome.runtime.lastError;
                done(error, !!error);
            });
            return;
        }
        render(state);
        try {
            const item = await getItem(id);
            if (!item || current !== state || itemId() !== id) return done(true);
            store.beginInstallWithManifest3(item, result => {
                const error = chrome.runtime.lastError;
                if (error || result) return done(true, result === 'user_cancelled');
                store.completeInstall(id, () => done(chrome.runtime.lastError));
            });
        } catch {
            done(true);
        }
    }, true);

    // The store replaces the detail view without a full navigation.
    new MutationObserver(update).observe(document.documentElement, {childList: true, subtree: true, characterData: true});
    window.navigation?.addEventListener('currententrychange', update);
    window.addEventListener('pageshow', event => {
        if (event.persisted) current = null;
        update();
    });
    document.addEventListener('visibilitychange', () => {
        if (!document.hidden && !current?.busy) {
            current = null;
            update();
        }
    });
    update();
})();
