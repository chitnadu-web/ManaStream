const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');

function dashboard({ repositories = [], plugins = [] } = {}) {
    const elements = new Map();
    const writes = [];
    const element = id => {
        if (!elements.has(id)) elements.set(id, {
            value: '', textContent: '', innerHTML: '', disabled: false,
            classList: { add() {}, remove() {}, toggle() {} },
            querySelectorAll(selector) {
                if (id !== 'pluginList' || selector !== '[data-approve]') return [];
                return plugins.map(p => ({ dataset: { approve: p.id, enabled: String(p.enabled), reviewed: String(p.reviewed) } }));
            }
        });
        return elements.get(id);
    };
    const db = {
        auth: { getSession: async () => ({ data: { session: null } }), onAuthStateChange() {} },
        from(table) {
            return {
                select: () => ({ order: async () => ({ data: table === 'cloudstream_repository_catalog' ? repositories : plugins, error: null }) }),
                insert: async row => { writes.push({ table, row }); return { error: null }; },
                update: row => ({ eq: async (_, id) => { writes.push({ table, row, id }); return { error: null }; } })
            };
        }
    };
    let script = fs.readFileSync(`${__dirname}/index.html`, 'utf8').match(/<script type="module">([\s\S]*?)<\/script>/)[1];
    script = script.replace(/^import .*$/m, '').replace('db.auth.onAuthStateChange(()=>showSession());showSession();', '');
    const context = vm.createContext({ createClient: () => db, document: { getElementById: element }, confirm: () => true });
    vm.runInContext(script, context);
    return { element, writes, run: source => vm.runInContext(source, context) };
}

test('registers plugin with repository and licence metadata', async () => {
    const repo = { id: 'repo-1', name: 'Test repository', manifest_url: 'https://example.test/repo.json' };
    const d = dashboard({ repositories: [repo] });
    await d.run('loadRepositories()');
    for (const [id, value] of Object.entries({
        pluginRepo: repo.id, pluginInternal: 'provider', pluginName: 'Provider',
        pluginVersion: '1', pluginApi: '1', pluginUrl: 'https://example.test/provider.cs3',
        pluginHash: 'a'.repeat(64), pluginLicense: 'MIT', pluginLicenseUrl: 'https://example.test/license'
    })) d.element(id).value = value;
    await d.element('pluginSave').onclick();
    const row = d.writes[0].row;
    assert.equal(row.repository_id, repo.id);
    assert.equal(row.repository_name, repo.name);
    assert.equal(row.license, 'MIT');
    assert.equal(row.license_url, 'https://example.test/license');
    assert.equal(row.reviewed, false);
    assert.equal(row.enabled, false);
});

test('repository toggle changes repository state without changing plugin approvals', async () => {
    const repo = { id: 'repo-1', name: 'Test repository', manifest_url: 'https://example.test/repo.json', enabled: false };
    const d = dashboard({ repositories: [repo] });
    let button;
    d.element('repoList').querySelectorAll = selector => {
        if (selector !== '[data-repo-toggle]') return [];
        button = { dataset: { repoToggle: repo.id, enabled: 'false' } };
        return [button];
    };
    await d.run('loadRepositories()');
    await button.onclick();
    assert.equal(d.writes.length, 1);
    assert.equal(d.writes[0].table, 'cloudstream_repository_catalog');
    assert.equal(d.writes[0].id, repo.id);
    assert.equal(d.writes[0].row.enabled, true);
});

test('legacy plugin cannot be approved without repository and licence metadata', async () => {
    const plugin = { id: 'plugin-1', enabled: false, reviewed: false };
    const d = dashboard({ plugins: [plugin] });
    let button;
    d.element('pluginList').querySelectorAll = selector => {
        if (selector !== '[data-approve]') return [];
        button = { dataset: { approve: plugin.id, enabled: 'false', reviewed: 'false' } };
        return [button];
    };
    await d.run('loadPlugins(false)');
    await button.onclick();
    assert.equal(d.writes.length, 0);
    assert.match(d.element('pluginMsg').textContent, /licence details/);
});

test('legacy plugin approval attaches supplied repository and licence metadata', async () => {
    const repo = { id: 'repo-1', name: 'Test repository', manifest_url: 'https://example.test/repo.json' };
    const plugin = { id: 'plugin-1', enabled: false, reviewed: false };
    const d = dashboard({ repositories: [repo], plugins: [plugin] });
    let button;
    d.element('pluginList').querySelectorAll = selector => {
        if (selector !== '[data-approve]') return [];
        button = { dataset: { approve: plugin.id, enabled: 'false', reviewed: 'false' } };
        return [button];
    };
    await d.run('loadRepositories()');
    d.element('pluginRepo').value = repo.id;
    d.element('pluginLicense').value = 'MIT';
    d.element('pluginLicenseUrl').value = 'https://example.test/license';
    await d.run('loadPlugins(false)');
    await button.onclick();
    assert.equal(d.writes[0].id, plugin.id);
    assert.equal(d.writes[0].row.repository_id, repo.id);
    assert.equal(d.writes[0].row.license, 'MIT');
    assert.equal(d.writes[0].row.reviewed, true);
    assert.equal(d.writes[0].row.enabled, true);
});
