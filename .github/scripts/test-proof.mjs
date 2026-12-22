// Proves that tests really ran: fails when the reports are missing, a test failed, or fewer tests ran than the floor.
// A suite that runs nothing exits 0 too, so a green step alone is not proof.
// Usage: node test-proof.mjs junit <reports folder> <floor>  |  jest <results.json> <floor>  |  self-test
// Raise the floor when tests are added. Lowering it needs a reason in the PR.
import { existsSync, mkdtempSync, readFileSync, readdirSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

function count(kind, path) {
  if (!existsSync(path)) throw new Error(`no test report at ${path}`);
  if (kind === 'jest') {
    const r = JSON.parse(readFileSync(path, 'utf8'));
    return { ran: r.numPassedTests + r.numFailedTests, failed: r.numFailedTests + (r.numRuntimeErrorTestSuites || 0) };
  }
  const sum = { ran: 0, failed: 0 };
  for (const file of readdirSync(path).filter((f) => /^TEST-.*\.xml$/.test(f))) {
    const suite = /<testsuite\s[^>]*>/.exec(readFileSync(join(path, file), 'utf8'))?.[0] ?? '';
    const n = (key) => Number(new RegExp(`\\s${key}="(\\d+)"`).exec(suite)?.[1] ?? 0);
    sum.ran += n('tests') - n('skipped');
    sum.failed += n('failures') + n('errors');
  }
  return sum;
}

function verdict(kind, path, floor) {
  if (!['junit', 'jest'].includes(kind) || !(Number(floor) > 0)) return 'usage: junit|jest <path> <floor above 0>';
  try {
    const { ran, failed } = count(kind, path);
    if (failed) return `${failed} failed`;
    if (ran < Number(floor)) return `only ${ran} tests ran, expected at least ${floor}`;
    console.log(`${ran} tests ran, 0 failed (floor ${floor})`);
    return null;
  } catch (e) {
    return e.message;
  }
}

// Every check needs a broken sample it must reject.
function selfTest() {
  const dir = mkdtempSync(join(tmpdir(), 'proof-'));
  const write = (name, text) => { writeFileSync(join(dir, name), text); return join(dir, name); };
  write('TEST-a.xml', '<testsuite name="a" tests="3" errors="0" skipped="1" failures="0">');
  const ok = write('ok.json', '{"numPassedTests":2,"numFailedTests":0}');
  const bad = write('bad.json', '{"numPassedTests":2,"numFailedTests":1}');
  const cases = [
    ['junit enough', verdict('junit', dir, 2), false], ['junit skipped tests do not count', verdict('junit', dir, 3), true],
    ['junit folder missing', verdict('junit', join(dir, 'none'), 1), true], ['jest enough', verdict('jest', ok, 2), false],
    ['jest too few', verdict('jest', ok, 3), true], ['jest failure', verdict('jest', bad, 1), true], ['floor of zero', verdict('jest', ok, 0), true],
  ];
  rmSync(dir, { recursive: true, force: true });
  const wrong = cases.filter(([, got, reject]) => Boolean(got) !== reject).map(([name]) => name);
  return wrong.length ? `self-test wrong: ${wrong.join(', ')}` : null;
}

const [kind, path, floor] = process.argv.slice(2);
const problem = kind === 'self-test' ? selfTest() : verdict(kind, path, floor);
if (problem) { console.error(`Test proof failed: ${problem}`); process.exit(1); }
