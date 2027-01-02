import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {test} from 'node:test';
import {runInNewContext} from 'node:vm';

const source = readFileSync(new URL('../../main/assets/via-engine/chrome-store.js', import.meta.url), 'utf8');
const id = 'a'.repeat(32);
const manifest = JSON.stringify({name: 'Example', version: '1', manifest_version: 3});

function detailData(itemId) {
    const data = [[itemId, null, 'Example', manifest]];
    return 'AF_initDataCallback({key: "ds:0", data:' + JSON.stringify(data) + ', sideChannel: {}});';
}

function page({origin = 'https://chromewebstore.google.com', userAgent = 'Android Mobile', parsing = false} = {}) {
    const label = {textContent: 'Add to Desktop'};
    const button = {
        isConnected: true,
        checkVisibility: () => true,
        querySelector: () => label,
        contains: element => element === button,
    };
    const handlers = {};
    const calls = [];
    const store = {
        getExtensionStatus: (_, reply) => reply('installable'),
        beginInstallWithManifest3: (details, reply) => {
            calls.push(details.id, details.manifest);
            reply('');
        },
        completeInstall: (itemId, reply) => {
            calls.push('install ' + itemId);
            reply();
        },
    };
    const location = {origin, pathname: '/detail/example/' + id};
    const context = {
        location,
        navigator: {userAgent},
        document: {
            documentElement: {lang: 'en'},
            body: parsing ? null : {},
            scripts: [{textContent: detailData(id)}],
            addEventListener: (name, handler) => { handlers[name] = handler; },
            querySelectorAll: () => parsing ? [] : [button],
        },
        chrome: {
            runtime: {},
            webstorePrivate: store,
            management: {
                uninstall(itemId, options, reply) {
                    assert.equal(options.showConfirmDialog, true);
                    calls.push('uninstall ' + itemId);
                    reply();
                },
            },
        },
        MutationObserver: class {
            constructor(callback) { handlers.update = callback; }
            observe(target) { assert.ok(target, 'the observed DOM node must exist at document start'); }
        },
        addEventListener() {},
    };
    context.window = context.top = context;
    runInNewContext(source, context);
    const click = (isTrusted = true) => handlers.click({
        target: button, isTrusted, preventDefault() {}, stopImmediatePropagation() {},
    });
    return {context, store, calls, label, click, handlers, button};
}

test('a document-start injection handles the first button before the load event', () => {
    const {context, handlers, label, button} = page({parsing: true});
    context.document.querySelectorAll = () => [button];
    handlers.update();
    assert.equal(label.textContent, 'Add to Chrome');
});

test('install, rerender and remove using the current store item', async () => {
    const {click, calls, label, handlers} = page();
    label.textContent = 'Add to Desktop';
    handlers.update();
    assert.equal(label.textContent, 'Add to Chrome');
    await click();
    assert.equal(label.textContent, 'Remove from Chrome');
    await click();
    assert.deepEqual(calls, [id, manifest, 'install ' + id, 'uninstall ' + id]);
    assert.equal(label.textContent, 'Add to Chrome');
});

test('cancellation and synthetic clicks never complete the install', async () => {
    const {store, calls, label, click} = page();
    await click(false);
    store.beginInstallWithManifest3 = (_, reply) => reply('user_cancelled');
    await click();
    assert.deepEqual(calls, []);
    assert.equal(label.textContent, 'Add to Chrome');
});

test('returning from extension settings refreshes the action for installed extensions', async () => {
    for (const status of ['enabled', 'disabled', 'terminated', 'corrupted']) {
        const {store, handlers, label, calls, click} = page();
        store.getExtensionStatus = (_, reply) => reply(status);
        handlers.visibilitychange();
        assert.equal(label.textContent, 'Remove from Chrome', status);
        await click();
        assert.deepEqual(calls, ['uninstall ' + id]);
        assert.equal(label.textContent, 'Add to Chrome');
    }
});

test('a detail response for a different extension cannot start an install', async () => {
    const {context, calls, click, label} = page();
    const wrongItem = detailData('b'.repeat(32));
    context.document.scripts = [{textContent: wrongItem}];
    context.fetch = async () => ({ok: true, text: async () => '<script>' + wrongItem + '</script>'});
    await click();
    assert.deepEqual(calls, []);
    assert.equal(label.textContent, 'Installation failed');
});

test('client navigation uses only the new detail manifest', async () => {
    const {context, handlers, click, calls} = page();
    const next = 'b'.repeat(32);
    context.location.pathname = '/detail/' + next;
    context.fetch = async () => ({ok: true, text: async () => '<script>' + detailData(next) + '</script>'});
    handlers.update();
    await click();
    assert.deepEqual(calls, [next, manifest, 'install ' + next]);
});

test('other hosts and desktop mode keep their original button', () => {
    for (const options of [{origin: 'https://example.org'}, {userAgent: 'X11; Linux x86_64'}]) {
        const {handlers, label} = page(options);
        assert.equal(handlers.click, undefined);
        assert.equal(label.textContent, 'Add to Desktop');
    }
});
