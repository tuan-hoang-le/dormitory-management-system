const Http = {
  async request(method, url, body) {
    const form = body instanceof FormData;
    let res;
    try {
      res = await fetch(url, {
        method,
        credentials: 'same-origin',
        headers: Http.headers(body !== undefined && !form),
        body: form ? body : body !== undefined ? JSON.stringify(body) : undefined
      });
    } catch (e) {
      throw Http.offline();
    }
    if (res.status === 401 && !url.endsWith('/api/auth/login')) {
      let msg = 'Phiên đăng nhập đã hết hạn';
      try { msg = (await res.json()).message || msg; } catch (e) { }
      sessionStorage.removeItem('ktx_user');
      sessionStorage.setItem('ktx_login_msg', msg);
      location.href = 'login.html';
      throw new Error(msg);
    }
    if (res.status === 204) return null;
    const text = await res.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch (e) { throw Http.offline(); }
    if (!res.ok) throw new Error((data && data.message) || `Lỗi ${res.status}`);
    return data;
  },
  headers(json) {
    const h = json ? { 'Content-Type': 'application/json' } : {};
    const u = JSON.parse(sessionStorage.getItem('ktx_user') || 'null');
    if (u && u.remote && u.id != null) h['X-Account-Id'] = String(u.id);
    return h;
  },
  offline() {
    const err = new Error('Không kết nối được máy chủ. Hãy chạy backend rồi mở trang qua http://localhost:8080');
    err.offline = true;
    return err;
  },
  get(url, params) {
    const qs = params ? Object.entries(params).filter(([, v]) => v !== '' && v !== null && v !== undefined && v !== false)
      .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`).join('&') : '';
    return this.request('GET', qs ? `${url}?${qs}` : url);
  },
  post(url, body) { return this.request('POST', url, body ?? {}); },
  upload(url, form) { return this.request('POST', url, form); },
  put(url, body) { return this.request('PUT', url, body); },
  del(url) { return this.request('DELETE', url); }
};

const ROLE_MAP = { ADMIN: 'admin', STAFF: 'staff', STUDENT: 'student' };

const RemoteAuth = {
  async login(username, password) {
    const u = await Http.post('/api/auth/login', { username, password });
    return RemoteAuth.remember(u);
  },
  async register(body) {
    return RemoteAuth.remember(await Http.post('/api/auth/register', body));
  },
  remember(u) {
    const user = { id: u.accountId, username: u.username, name: u.fullName, role: ROLE_MAP[u.role], studentId: u.studentId, buildings: u.buildings || null, remote: true };
    sessionStorage.setItem('ktx_user', JSON.stringify(user));
    return user;
  },
  async logout() {
    try { await Http.post('/api/auth/logout'); } catch (e) { }
  }
};
