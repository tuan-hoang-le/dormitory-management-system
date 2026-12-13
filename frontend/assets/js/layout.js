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
  { id: 'rooms', label: 'Phòng ở', studentLabel: 'Phòng của tôi', icon: 'bi-door-open-fill', href: 'rooms.html', perm: 'rooms.view' },
  { id: 'registrations', label: 'Đăng ký & phân phòng', studentLabel: 'Đăng ký ở', icon: 'bi-clipboard-check-fill', href: 'registrations.html', perm: ['registrations.submit', 'registrations.review'] },
  { id: 'contracts', label: 'Hợp đồng', studentLabel: 'Hợp đồng của tôi', icon: 'bi-file-earmark-text-fill', href: 'contracts.html', perm: ['contracts.viewOwn', 'contracts.viewAll'] },
  { id: 'payments', label: 'Thu phí', studentLabel: 'Hóa đơn & thanh toán', icon: 'bi-cash-coin', href: 'payments.html', perm: ['invoices.viewOwn', 'billing.operate'] },
  { id: 'requests', label: 'Sự cố & yêu cầu', studentLabel: 'Báo sự cố', icon: 'bi-tools', href: 'requests.html', perm: ['requests.submit', 'requests.handle'] },
  { id: 'reports', label: 'Thống kê & báo cáo', icon: 'bi-bar-chart-fill', href: 'reports.html', perm: 'reports.operational' },
  { id: 'approvals', label: 'Đề xuất & phê duyệt', icon: 'bi-check2-square', href: 'approvals.html', perm: ['approvals.submit', 'approvals.review'] },
  { id: 'staff', label: 'Quản lý nhân viên', icon: 'bi-person-workspace', href: 'staff.html', perm: 'staff.manage' },
  { id: 'accounts', label: 'Tài khoản & phân quyền', icon: 'bi-shield-lock-fill', href: 'accounts.html', perm: 'accounts.manage' }
  // Tạm ẩn chức năng "Quyền của tôi" (không dùng nữa):
  // { id: 'permissions', label: 'Quyền của tôi', icon: 'bi-person-badge', href: 'permissions.html', perm: 'dashboard.view' }
];
const ROLE_NAME = { admin: 'Quản trị viên', staff: 'Nhân viên', student: 'Sinh viên' };

const Layout = {
  setTitle(t) { const h = document.getElementById('pageTitle'); if (h) h.textContent = t; document.title = `${t} | Quản lý Ký túc xá`; },
  mount(pageId, title) {
    const user = Auth.require();
    if (!user) return null;
    const menuItem = MENU.find(m => m.id === pageId);
    const allowed = m => [].concat(m.perm).some(p => can(p, user.role));
    if (menuItem && !allowed(menuItem)) { location.href = 'dashboard.html'; return null; }
    // Sinh viên không "quản lý" gì cả: dùng tên riêng cho menu và tiêu đề trang.
    const labelOf = m => (user.role === 'student' && m.studentLabel) || m.label;
    if (user.role === 'student' && menuItem && menuItem.studentLabel) {
      title = menuItem.studentLabel;
      document.title = `${title} | Quản lý Ký túc xá`;
    }
    const items = MENU.filter(allowed)
      .map(m => `<a class="nav-item ${m.id === pageId ? 'active' : ''}" href="${m.href}"><i class="bi ${m.icon}"></i>${labelOf(m)}</a>`).join('');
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
            <h1 id="pageTitle">${UI.esc(title)}</h1>
          </div>
          <div class="d-flex align-items-center gap-3">
          <div class="dropdown" id="notif">
            <button class="btn btn-light notif-btn position-relative" data-bs-toggle="dropdown" data-bs-auto-close="outside" title="Thông báo" aria-label="Thông báo">
              <i class="bi bi-bell"></i><span class="notif-badge d-none" id="notifBadge"></span>
            </button>
            <div class="dropdown-menu dropdown-menu-end notif-menu p-0 shadow">
              <div class="d-flex justify-content-between align-items-center px-3 py-2 border-bottom">
                <span class="fw-bold">Thông báo</span>
                <button class="btn btn-link btn-sm p-0 text-decoration-none" id="notifReadAll">Đánh dấu đã đọc tất cả</button>
              </div>
              <div class="notif-list" id="notifList"></div>
            </div>
          </div>
          <div class="dropdown">
            <a href="#" class="d-flex align-items-center gap-2 text-decoration-none text-dark" data-bs-toggle="dropdown">
              <div class="text-end d-none d-sm-block"><div class="fw-semibold" style="line-height:1">${UI.esc(user.name)}</div>
              <small class="text-muted">${ROLE_NAME[user.role]}${scopeText ? ' · ' + UI.esc(scopeText) : ''}</small></div>
              <div class="avatar">${UI.esc(user.name.trim().split(' ').pop()[0] || '?')}</div>
            </a>
            <ul class="dropdown-menu dropdown-menu-end">
              <!-- Tạm ẩn "Quyền của tôi": <li><a class="dropdown-item" href="permissions.html"><i class="bi bi-person-badge me-2"></i>Quyền của tôi</a></li> -->
              ${can('profile.self', user.role) ? '<li><a class="dropdown-item" href="#" id="btnProfile"><i class="bi bi-person-vcard me-2"></i>Thông tin cá nhân</a></li>' : ''}
              <li><a class="dropdown-item" href="#" id="btnChangePw"><i class="bi bi-key me-2"></i>Đổi mật khẩu</a></li>
              <li><hr class="dropdown-divider"></li>
              <li><a class="dropdown-item text-danger" href="#" id="btnLogout"><i class="bi bi-box-arrow-right me-2"></i>Đăng xuất</a></li>
            </ul>
          </div>
          </div>
        </header>
        <main id="content"></main>
      </div>`;
    document.getElementById('toggleSide').onclick = () => document.getElementById('sidebar').classList.toggle('open');
    document.getElementById('btnLogout').onclick = e => { e.preventDefault(); Auth.logout(); };
    document.getElementById('btnChangePw').onclick = e => { e.preventDefault(); Layout.changePassword(); };
    const btnProfile = document.getElementById('btnProfile');
    if (btnProfile) btnProfile.onclick = e => { e.preventDefault(); Layout.openProfile(); };
    Notifications.init();
    return user;
  },

  async openProfile() {
    let s;
    try { s = await Http.get('/api/students/me'); }
    catch (e) { UI.toast(e.message, 'error'); return; }
    UI.modal({
      title: `Thông tin cá nhân — ${s.studentCode}`, submitText: 'Lưu thay đổi', size: 'modal-lg',
      body: `<div class="row g-3">
        <div class="col-md-4"><div class="small text-muted">Mã sinh viên</div><div class="fw-semibold">${UI.esc(s.studentCode)}</div></div>
        <div class="col-md-5"><div class="small text-muted">Họ và tên</div><div class="fw-semibold">${UI.esc(s.fullName)}</div></div>
        <div class="col-md-3"><div class="small text-muted">Giới tính</div>${UI.esc(s.gender || '—')}</div>
        <div class="col-md-4"><div class="small text-muted">Ngày sinh</div>${UI.date(s.dateOfBirth)}</div>
        <div class="col-md-4"><div class="small text-muted">Lớp / Khoa</div>${UI.esc(s.className || '—')}${s.faculty ? ' · ' + UI.esc(s.faculty) : ''}</div>
        <div class="col-md-4"><div class="small text-muted">Phòng đang ở</div>${s.roomCode ? `<span class="badge-s b-blue">${UI.esc(s.roomCode)}</span>` : '<span class="text-muted">Chưa phân phòng</span>'}</div>
        <div class="col-12"><hr class="my-1"><div class="small text-muted">Bạn có thể tự cập nhật thông tin liên hệ bên dưới.</div></div>
        ${UI.field('Số điện thoại', `<input name="phoneNumber" class="form-control" maxlength="20" pattern="^(0|\\+84)\\d{8,10}$" value="${UI.esc(s.phoneNumber || '')}" placeholder="09xxxxxxxx">`, 6)}
        ${UI.field('Email', `<input name="email" type="email" class="form-control" maxlength="100" value="${UI.esc(s.email || '')}">`, 6)}
        ${UI.field('Địa chỉ thường trú', `<input name="address" class="form-control" maxlength="255" value="${UI.esc(s.address || '')}">`, 12)}
      </div>`,
      onSubmit: async d => {
        await Http.put('/api/students/me', {
          phoneNumber: d.phoneNumber.trim() || null,
          email: d.email.trim() || null,
          address: d.address.trim() || null
        });
        UI.toast('Đã cập nhật thông tin cá nhân');
      }
    });
  },

  changePassword() {
    UI.modal({
      title: 'Đổi mật khẩu', submitText: 'Đổi mật khẩu',
      body: `<div class="row g-3">
        ${UI.field('Mật khẩu hiện tại', '<input name="currentPassword" type="password" class="form-control" required autocomplete="current-password">')}
        ${UI.field('Mật khẩu mới', '<input name="newPassword" type="password" class="form-control" required minlength="8" autocomplete="new-password">', 6, 'Tối thiểu 8 ký tự, có cả chữ và số')}
        ${UI.field('Nhập lại mật khẩu mới', '<input name="confirm" type="password" class="form-control" required autocomplete="new-password">', 6)}
      </div>`,
      onSubmit: async d => {
        if (d.newPassword !== d.confirm) throw new Error('Mật khẩu nhập lại không khớp');
        if (!/[A-Za-z]/.test(d.newPassword) || !/\d/.test(d.newPassword)) throw new Error('Mật khẩu mới phải có cả chữ và số');
        await Http.post('/api/auth/change-password', { currentPassword: d.currentPassword, newPassword: d.newPassword });
        UI.toast('Đã đổi mật khẩu');
      }
    });
  }
};

/**
 * Link sâu từ thông báo: trang đọc tham số (?id=, ?tab=...) đúng một lần rồi xóa khỏi URL,
 * để các lần tải lại danh sách sau thao tác không mở lại cửa sổ chi tiết.
 */
const DeepLink = {
  params: new URLSearchParams(location.search),
  take(key) {
    const v = this.params.get(key);
    if (v === null) return null;
    this.params.delete(key);
    const qs = this.params.toString();
    history.replaceState(null, '', location.pathname + (qs ? '?' + qs : ''));
    return v;
  },
  /** Cuộn tới và tô sáng dòng có data-row-id = id. */
  highlight(container, id) {
    const row = container.querySelector(`[data-row-id="${CSS.escape(String(id))}"]`);
    if (!row) return false;
    row.classList.add('row-flash');
    row.scrollIntoView({ block: 'center', behavior: 'smooth' });
    return true;
  }
};

/** Chuông thông báo cạnh avatar: đếm chưa đọc (cập nhật 30 giây/lần), danh sách, bấm để tới đúng chức năng. */
const Notifications = {
  unread: null,
  items: [],
  ICONS: {
    REGISTRATION: 'bi-clipboard-check', ASSIGNMENT: 'bi-door-open', CONTRACT: 'bi-file-earmark-text',
    INVOICE: 'bi-receipt', PAYMENT: 'bi-cash-coin', REQUEST: 'bi-tools', APPROVAL: 'bi-check2-square',
    STAFF: 'bi-geo-alt', ACCOUNT: 'bi-person-plus'
  },

  init() {
    const root = document.getElementById('notif');
    if (!root) return;
    root.addEventListener('show.bs.dropdown', () => this.loadList());
    document.getElementById('notifReadAll').onclick = async () => {
      try { await Http.post('/api/notifications/read-all'); this.items.forEach(i => { i.read = true; }); this.setCount(0); this.render(); }
      catch (e) { UI.toast(e.message, 'error'); }
    };
    document.getElementById('notifList').onclick = e => {
      const a = e.target.closest('[data-nid]');
      if (!a) return;
      e.preventDefault();
      this.open(this.items.find(i => i.id == a.dataset.nid));
    };
    this.refreshCount();
    setInterval(() => { if (!document.hidden) this.refreshCount(); }, 30000);
    document.addEventListener('visibilitychange', () => { if (!document.hidden) this.refreshCount(); });
  },

  async refreshCount() {
    try { this.setCount((await Http.get('/api/notifications/unread-count')).unread); } catch (e) { /* mất kết nối tạm thời: thử lại lần sau */ }
  },

  setCount(n) {
    const prev = this.unread;
    this.unread = n;
    const badge = document.getElementById('notifBadge');
    if (badge) {
      badge.textContent = n > 99 ? '99+' : n;
      badge.classList.toggle('d-none', !n);
    }
    if (prev !== null && n > prev) {
      UI.toast(`Bạn có ${n - prev} thông báo mới`, 'info');
      // Trang đang mở (ví dụ Tổng quan) có thể tải lại số liệu.
      window.dispatchEvent(new CustomEvent('ktx:data-changed'));
    }
  },

  async loadList() {
    const list = document.getElementById('notifList');
    list.innerHTML = '<div class="text-center text-muted py-4"><span class="spinner-border spinner-border-sm"></span></div>';
    try {
      const d = await Http.get('/api/notifications', { limit: 30 });
      this.items = d.items;
      this.unread = d.unread;
      this.setCount(d.unread);
      this.render();
    } catch (e) {
      list.innerHTML = `<div class="text-danger small p-3">${UI.esc(e.message)}</div>`;
    }
  },

  render() {
    const list = document.getElementById('notifList');
    list.innerHTML = this.items.map(n => `
      <a href="${UI.esc(n.link || '#')}" class="notif-item ${n.read ? '' : 'unread'}" data-nid="${n.id}">
        <div class="ni-icon"><i class="bi ${this.ICONS[n.type.split('_')[0]] || 'bi-bell'}"></i></div>
        <div class="flex-grow-1 min-w-0">
          <div class="ni-title">${UI.esc(n.title)}</div>
          ${n.message ? `<div class="ni-msg">${UI.esc(n.message)}</div>` : ''}
          <div class="ni-time">${this.ago(n.createdAt)}</div>
        </div>
        ${n.read ? '' : '<span class="ni-dot"></span>'}
      </a>`).join('') || '<div class="text-center text-muted small py-4"><i class="bi bi-bell-slash d-block fs-4 mb-1"></i>Chưa có thông báo nào</div>';
  },

  async open(n) {
    if (!n) return;
    if (!n.read) { try { await Http.post(`/api/notifications/${n.id}/read`); } catch (e) { } }
    if (n.link) location.href = n.link;
    else { n.read = true; this.render(); this.refreshCount(); }
  },

  ago(iso) {
    const s = Math.max(0, (Date.now() - new Date(iso).getTime()) / 1000);
    if (s < 60) return 'Vừa xong';
    if (s < 3600) return `${Math.floor(s / 60)} phút trước`;
    if (s < 86400) return `${Math.floor(s / 3600)} giờ trước`;
    if (s < 7 * 86400) return `${Math.floor(s / 86400)} ngày trước`;
    return UI.datetime(iso);
  }
};
