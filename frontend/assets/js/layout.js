/** Xác thực (mock) + dựng khung giao diện theo vai trò. */
const Auth = {
  user() { return JSON.parse(sessionStorage.getItem('ktx_user') || 'null'); },
  login(username, password) {
    const a = API.list('accounts').find(x => x.username === username && x.password === password);
    if (!a) return false;
    sessionStorage.setItem('ktx_user', JSON.stringify(a));
    return true;
  },
  async logout() {
    const u = this.user();
    if (u && u.remote && typeof RemoteAuth !== 'undefined') await RemoteAuth.logout();
    sessionStorage.removeItem('ktx_user');
    location.href = 'login.html';
  },
  require() { const u = this.user(); if (!u) { location.href = 'login.html'; } return u; }
};

const MENU = [
  { id: 'dashboard', label: 'Tổng quan', icon: 'bi-grid-1x2-fill', href: 'dashboard.html', roles: ['admin', 'staff', 'student'] },
  { id: 'students', label: 'Sinh viên', icon: 'bi-people-fill', href: 'students.html', roles: ['admin', 'staff'] },
  { id: 'rooms', label: 'Phòng ở', icon: 'bi-door-open-fill', href: 'rooms.html', roles: ['admin', 'staff', 'student'] },
  { id: 'registrations', label: 'Đăng ký & phân phòng', icon: 'bi-clipboard-check-fill', href: 'registrations.html', roles: ['admin', 'staff', 'student'] },
  { id: 'contracts', label: 'Hợp đồng', icon: 'bi-file-earmark-text-fill', href: 'contracts.html', roles: ['admin', 'staff', 'student'] },
  { id: 'payments', label: 'Thu phí', icon: 'bi-cash-coin', href: 'payments.html', roles: ['admin', 'staff', 'student'] },
  { id: 'requests', label: 'Sự cố & yêu cầu', icon: 'bi-tools', href: 'requests.html', roles: ['admin', 'staff', 'student'] },
  { id: 'reports', label: 'Thống kê & báo cáo', icon: 'bi-bar-chart-fill', href: 'reports.html', roles: ['admin', 'staff'] },
  { id: 'accounts', label: 'Tài khoản & phân quyền', icon: 'bi-shield-lock-fill', href: 'accounts.html', roles: ['admin'] }
];
const ROLE_NAME = { admin: 'Quản trị viên', staff: 'Nhân viên', student: 'Sinh viên' };

const Layout = {
  mount(pageId, title) {
    const user = Auth.require();
    if (!user) return null;
    const items = MENU.filter(m => m.roles.includes(user.role))
      .map(m => `<a class="nav-item ${m.id === pageId ? 'active' : ''}" href="${m.href}"><i class="bi ${m.icon}"></i>${m.label}</a>`).join('');
    document.getElementById('app').innerHTML = `
      <aside class="sidebar" id="sidebar">
        <div class="brand"><i class="bi bi-building"></i> Ký Túc Xá</div>
        <div class="menu-label">Menu</div>${items}
      </aside>
      <div class="main">
        <header class="topbar">
          <div class="d-flex align-items-center gap-3">
            <button class="btn btn-light d-lg-none" id="toggleSide"><i class="bi bi-list"></i></button>
            <h1>${title}</h1>
          </div>
          <div class="dropdown">
            <a href="#" class="d-flex align-items-center gap-2 text-decoration-none text-dark" data-bs-toggle="dropdown">
              <div class="text-end d-none d-sm-block"><div class="fw-semibold" style="line-height:1">${user.name}</div>
              <small class="text-muted">${ROLE_NAME[user.role]}</small></div>
              <div class="avatar">${user.name.trim().split(' ').pop()[0]}</div>
            </a>
            <ul class="dropdown-menu dropdown-menu-end">
              <li><a class="dropdown-item" href="#" id="btnReset"><i class="bi bi-arrow-counterclockwise me-2"></i>Reset dữ liệu mẫu</a></li>
              <li><a class="dropdown-item text-danger" href="#" id="btnLogout"><i class="bi bi-box-arrow-right me-2"></i>Đăng xuất</a></li>
            </ul>
          </div>
        </header>
        <main id="content"></main>
      </div>`;
    document.getElementById('toggleSide').onclick = () => document.getElementById('sidebar').classList.toggle('open');
    document.getElementById('btnLogout').onclick = e => { e.preventDefault(); Auth.logout(); };
    document.getElementById('btnReset').onclick = e => { e.preventDefault(); API.reset(); location.reload(); };
    return user;
  }
};
