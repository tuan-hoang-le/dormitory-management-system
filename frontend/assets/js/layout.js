/** Phiên đăng nhập phía giao diện (thông tin hiển thị); backend mới là nơi xác thực thật. */
const Auth = {
  user() { return JSON.parse(sessionStorage.getItem('ktx_user') || 'null'); },
  async logout() {
    await RemoteAuth.logout();
    sessionStorage.removeItem('ktx_user');
    location.href = 'login.html';
  },
  require() { const u = this.user(); if (!u) { location.href = 'login.html'; } return u; }
};

const MENU = [
  { id: 'dashboard', label: 'Tổng quan', icon: 'bi-grid-1x2-fill', href: 'dashboard.html', perm: 'dashboard.view' },
  { id: 'students', label: 'Sinh viên', icon: 'bi-people-fill', href: 'students.html', perm: 'students.view' },
  { id: 'rooms', label: 'Phòng ở', icon: 'bi-door-open-fill', href: 'rooms.html', perm: 'rooms.view' },
  { id: 'registrations', label: 'Đăng ký & phân phòng', icon: 'bi-clipboard-check-fill', href: 'registrations.html', perm: ['registrations.submit', 'registrations.review'] },
  { id: 'contracts', label: 'Hợp đồng', icon: 'bi-file-earmark-text-fill', href: 'contracts.html', perm: ['contracts.viewOwn', 'contracts.viewAll'] },
  { id: 'payments', label: 'Thu phí', icon: 'bi-cash-coin', href: 'payments.html', perm: ['invoices.viewOwn', 'billing.operate'] },
  { id: 'requests', label: 'Sự cố & yêu cầu', icon: 'bi-tools', href: 'requests.html', perm: ['requests.submit', 'requests.handle'] },
  { id: 'reports', label: 'Thống kê & báo cáo', icon: 'bi-bar-chart-fill', href: 'reports.html', perm: 'reports.operational' },
  { id: 'approvals', label: 'Đề xuất & phê duyệt', icon: 'bi-check2-square', href: 'approvals.html', perm: ['approvals.submit', 'approvals.review'] },
  { id: 'accounts', label: 'Tài khoản & phân quyền', icon: 'bi-shield-lock-fill', href: 'accounts.html', perm: 'accounts.manage' },
  { id: 'permissions', label: 'Quyền của tôi', icon: 'bi-person-badge', href: 'permissions.html', perm: 'dashboard.view' }
];
const ROLE_NAME = { admin: 'Quản trị viên', staff: 'Nhân viên', student: 'Sinh viên' };

const Layout = {
  mount(pageId, title) {
    const user = Auth.require();
    if (!user) return null;
    const menuItem = MENU.find(m => m.id === pageId);
    const allowed = m => [].concat(m.perm).some(p => can(p, user.role));
    if (menuItem && !allowed(menuItem)) { location.href = 'dashboard.html'; return null; }
    const items = MENU.filter(allowed)
      .map(m => `<a class="nav-item ${m.id === pageId ? 'active' : ''}" href="${m.href}"><i class="bi ${m.icon}"></i>${m.label}</a>`).join('');
    const scopeText = user.role === 'staff'
      ? (user.buildings && user.buildings.length ? `Tòa ${user.buildings.join(', ')}` : 'Tất cả các tòa')
      : '';
    document.getElementById('app').innerHTML = `
      <aside class="sidebar" id="sidebar">
        <div class="brand"><i class="bi bi-building"></i> Ký Túc Xá</div>
        <div class="menu-label">Menu</div>${items}
      </aside>
      <div class="main">
        <header class="topbar">
          <div class="d-flex align-items-center gap-3">
            <button class="btn btn-light d-lg-none" id="toggleSide"><i class="bi bi-list"></i></button>
            <h1>${UI.esc(title)}</h1>
          </div>
          <div class="dropdown">
            <a href="#" class="d-flex align-items-center gap-2 text-decoration-none text-dark" data-bs-toggle="dropdown">
              <div class="text-end d-none d-sm-block"><div class="fw-semibold" style="line-height:1">${UI.esc(user.name)}</div>
              <small class="text-muted">${ROLE_NAME[user.role]}${scopeText ? ' · ' + UI.esc(scopeText) : ''}</small></div>
              <div class="avatar">${UI.esc(user.name.trim().split(' ').pop()[0] || '?')}</div>
            </a>
            <ul class="dropdown-menu dropdown-menu-end">
              <li><a class="dropdown-item" href="permissions.html"><i class="bi bi-person-badge me-2"></i>Quyền của tôi</a></li>
              <li><a class="dropdown-item" href="#" id="btnChangePw"><i class="bi bi-key me-2"></i>Đổi mật khẩu</a></li>
              <li><hr class="dropdown-divider"></li>
              <li><a class="dropdown-item text-danger" href="#" id="btnLogout"><i class="bi bi-box-arrow-right me-2"></i>Đăng xuất</a></li>
            </ul>
          </div>
        </header>
        <main id="content"></main>
      </div>`;
    document.getElementById('toggleSide').onclick = () => document.getElementById('sidebar').classList.toggle('open');
    document.getElementById('btnLogout').onclick = e => { e.preventDefault(); Auth.logout(); };
    document.getElementById('btnChangePw').onclick = e => { e.preventDefault(); Layout.changePassword(); };
    return user;
  },

  changePassword() {
    UI.modal({
      title: 'Đổi mật khẩu', submitText: 'Đổi mật khẩu',
      body: `<div class="row g-3">
        ${UI.field('Mật khẩu hiện tại', '<input name="currentPassword" type="password" class="form-control" required autocomplete="current-password">')}
        ${UI.field('Mật khẩu mới', '<input name="newPassword" type="password" class="form-control" required minlength="6" autocomplete="new-password">', 6)}
        ${UI.field('Nhập lại mật khẩu mới', '<input name="confirm" type="password" class="form-control" required autocomplete="new-password">', 6)}
      </div>`,
      onSubmit: async d => {
        if (d.newPassword !== d.confirm) throw new Error('Mật khẩu nhập lại không khớp');
        await Http.post('/api/auth/change-password', { currentPassword: d.currentPassword, newPassword: d.newPassword });
        UI.toast('Đã đổi mật khẩu');
      }
    });
  }
};
