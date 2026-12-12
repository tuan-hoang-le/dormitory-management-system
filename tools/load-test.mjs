// Đo chịu tải hệ thống quản lý ký túc xá.
// Chạy (backend đang chạy ở http://localhost:8080, dữ liệu mẫu đã nạp):
//   node tools/load-test.mjs                 -> mặc định 2000 người dùng đồng thời
//   node tools/load-test.mjs 1000            -> 1000 người dùng đồng thời
//   BASE_URL=http://host:8080 node tools/load-test.mjs 2000
//
// Kịch bản (mô phỏng giờ cao điểm sinh viên vào xem hóa đơn):
//   1. Đăng nhập: tạo N phiên đăng nhập (mật khẩu BCrypt – bước tốn CPU nhất), đồng thời tối đa 200.
//   2. Bùng nổ: N request /api/dashboard bắn CÙNG LÚC (mỗi phiên 1 request).
//   3. Duy trì: N người dùng, mỗi người mở 5 trang liên tiếp (dashboard, hợp đồng, hóa đơn, sự cố, phòng),
//      tất cả chạy song song => 5N request.
import { setTimeout as sleep } from 'node:timers/promises';

const BASE = process.env.BASE_URL || 'http://localhost:8080';
const USERS = Number(process.argv[2] || 2000);
const ACCOUNTS = ['sv001', 'sv002', 'sv003', 'sv005', 'staff', 'admin'];
const PASSWORD = process.env.DEMO_PASSWORD || '123456';

const pct = (arr, p) => arr.length ? arr[Math.min(arr.length - 1, Math.floor(arr.length * p))] : 0;
function report(name, results, wallMs) {
  const ok = results.filter(r => r.ok);
  const lat = ok.map(r => r.ms).sort((a, b) => a - b);
  const codes = {};
  results.forEach(r => { codes[r.status] = (codes[r.status] || 0) + 1; });
  console.log(`\n== ${name}`);
  console.log(`   request: ${results.length} | thành công: ${ok.length} | lỗi: ${results.length - ok.length} | mã: ${JSON.stringify(codes)}`);
  console.log(`   thời gian tổng: ${(wallMs / 1000).toFixed(2)} s | thông lượng: ${(results.length / (wallMs / 1000)).toFixed(0)} req/s`);
  console.log(`   độ trễ (ms): p50=${pct(lat, 0.5).toFixed(0)}  p90=${pct(lat, 0.9).toFixed(0)}  p99=${pct(lat, 0.99).toFixed(0)}  max=${(lat.at(-1) || 0).toFixed(0)}`);
  return { name, total: results.length, ok: ok.length, p50: pct(lat, 0.5), p99: pct(lat, 0.99), rps: results.length / (wallMs / 1000) };
}

async function call(path, { method = 'GET', body, cookie, accountId } = {}) {
  const t = performance.now();
  try {
    const headers = {};
    if (body) headers['Content-Type'] = 'application/json';
    if (cookie) headers.Cookie = cookie;
    if (accountId) headers['X-Account-Id'] = String(accountId);
    const res = await fetch(BASE + path, { method, headers, body: body ? JSON.stringify(body) : undefined });
    const text = await res.text();
    return { ok: res.ok, status: res.status, ms: performance.now() - t, res, text };
  } catch (e) {
    return { ok: false, status: 'NET:' + (e.cause?.code || e.message), ms: performance.now() - t };
  }
}

async function pool(items, concurrency, fn) {
  const out = new Array(items.length);
  let i = 0;
  await Promise.all(Array.from({ length: Math.min(concurrency, items.length) }, async () => {
    while (i < items.length) { const k = i++; out[k] = await fn(items[k], k); }
  }));
  return out;
}

console.log(`Đo tải ${BASE} với ${USERS} người dùng đồng thời`);
const ping = await call('/login.html');
if (!ping.ok) { console.error('Không kết nối được backend:', ping.status); process.exit(1); }

// 1. Đăng nhập
let t0 = performance.now();
const logins = await pool(Array.from({ length: USERS }, (_, i) => ACCOUNTS[i % ACCOUNTS.length]), 200, async u => {
  const r = await call('/api/auth/login', { method: 'POST', body: { username: u, password: PASSWORD } });
  if (r.ok) {
    r.cookie = (r.res.headers.getSetCookie?.() || []).map(c => c.split(';')[0]).join('; ');
    r.accountId = JSON.parse(r.text).accountId;
  }
  return r;
});
const summary = [report(`1. Đăng nhập ${USERS} phiên (tối đa 200 song song)`, logins, performance.now() - t0)];
const sessions = logins.filter(r => r.ok);
if (!sessions.length) { console.error('Không tạo được phiên nào'); process.exit(1); }
await sleep(500);

// 2. Bùng nổ: tất cả cùng lúc
t0 = performance.now();
const burst = await Promise.all(Array.from({ length: USERS }, (_, i) => {
  const s = sessions[i % sessions.length];
  return call('/api/dashboard', { cookie: s.cookie, accountId: s.accountId });
}));
summary.push(report(`2. ${USERS} request /api/dashboard CÙNG LÚC`, burst, performance.now() - t0));
await sleep(500);

// 3. Duy trì: mỗi người dùng mở 5 trang liên tiếp, N người song song
const PAGES = ['/api/dashboard', '/api/contracts', '/api/invoices', '/api/maintenance-requests', '/api/rooms'];
t0 = performance.now();
const flows = await Promise.all(Array.from({ length: USERS }, async (_, i) => {
  const s = sessions[i % sessions.length];
  const rs = [];
  for (const p of PAGES) rs.push(await call(p, { cookie: s.cookie, accountId: s.accountId }));
  return rs;
}));
summary.push(report(`3. ${USERS} người dùng × ${PAGES.length} trang song song (${USERS * PAGES.length} request)`, flows.flat(), performance.now() - t0));

console.log('\nTóm tắt:');
console.table(summary.map(s => ({ 'Kịch bản': s.name, 'Request': s.total, 'Thành công': s.ok, 'p50 (ms)': Math.round(s.p50), 'p99 (ms)': Math.round(s.p99), 'req/s': Math.round(s.rps) })));
const failed = summary.some(s => s.ok < s.total);
process.exit(failed ? 2 : 0);
