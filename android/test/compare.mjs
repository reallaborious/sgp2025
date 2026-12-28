import { readFileSync } from 'node:fs';
import { runInNewContext } from 'node:vm';
import { spawnSync } from 'node:child_process';
import assert from 'node:assert/strict';

function bookmarklet(theme) {
  const source = readFileSync(new URL('../../spgp-' + theme + '.js', import.meta.url), 'utf8');
  const entry = 'try{ui()}';
  assert.equal(source.split(entry).length, 2);
  const prefill = source.match(/value:(host\.replace\(.*?\)),autocomplete/);
  assert.ok(prefill);
  const context = {};
  runInNewContext(source.replace(entry,
    'try{globalThis.api={gp,e,prefill:host=>' + prefill[1] + '}}'), context);
  return context.api;
}

const dark = bookmarklet('dark');
const light = bookmarklet('white');
const fixtures = [
  ['demo', 'www.Example.test', ''],
  ['🔑Мачка', 'ПРИМЕР.ТЕСТ', '密碼🪐'],
  ['a'.repeat(70), 'HTTPS://user:demo@A.B.Example.co.uk:443/path?q=x', ' '],
  ['e\u0301', 'sub.例子.测试', 'é'],
  [' with spaces ', 'localhost', ' !@#$%^&* '],
  ['demo-5', 'a.b.test.', ''],
  ['demo-6', '127.0.0.1:8443', 'suffix'],
  ['demo-7', '/unmatched/Path', ''],
  ['demo-8', 'www.test', ''],
  ['demo-9', 'www.www.site.test', '']
];

const rows = [];
const seen = new Set();
for (const [master, domain, secret] of fixtures) {
  for (const trim of [false, true]) {
    for (const special of [false, true]) {
      for (let length = 4; length <= 24; length++) {
        const args = [master, domain, length, secret, trim, 10, special];
        const expected = dark.gp(...args);
        if (expected !== light.gp(...args) || dark.e(domain, trim) !== light.e(domain, trim)
            || dark.prefill(domain) !== light.prefill(domain)) throw Error('Reference mismatch');
        const symbols = expected.match(/[^a-zA-Z0-9]/g) || [];
        symbols.forEach(s => seen.add(s));
        assert.equal(symbols.length, special ? Math.ceil(length / 8) : 0);
        assert.equal(expected.length, length);
        rows.push([...args.slice(0, 5), special, expected, dark.e(domain, trim), dark.prefill(domain)]
          .map(x => Buffer.from(String(x)).toString('base64')).join('\t'));
      }
    }
  }
}
assert.equal([...seen].sort().join(''), [...'!@#$%^&*'].sort().join(''));
const result = spawnSync('java', ['-cp', process.argv[2], 'app.spgp.Check'],
  { input: rows.join('\n'), stdio: ['pipe', 'inherit', 'inherit'] });
if (result.status !== 0) throw Error('JVM verification failed');
