(() => {
  const user = Layout.mount('accounts', 'Tài khoản & phân quyền');
  if (!user) return;
  const root = document.getElementById('content');
  if (user.role !== 'admin') {
    root.innerHTML = '<div class="alert alert-danger">Chỉ Quản trị viên (ADMIN) mới có quyền quản lý tài khoản và phân quyền.</div>';
    return;
  }

  const state = { q: '', role: '', status: '', rows: [], scope: {} };
  root.innerHTML = `
    <div class="card-x">
      <div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
        <div class="d-flex flex-wrap gap-2">
          <div class="input-group" style="max-width:280px">
            <span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" aria-label="Tìm kiếm tài khoản" placeholder="Tên đăng nhập, họ tên...">
          </div>
          <select id="fRole" class="form-select" aria-label="Lọc vai trò" style="width:auto">${UI.options('role', '', 'Tất cả vai trò')}</select>
          <select id="fStatus" class="form-select" aria-label="Lọc trạng thái tài khoản" style="width:auto">${UI.options('accountStatus', '', 'Tất cả trạng thái')}</select>
        </div>
        <button class="btn btn-primary" id="btnAdd"><i class="bi bi-plus-lg me-1"></i>Thêm tài khoản</button>
      </div>
      <div class="table-responsive"><table class="table table-x">
        <thead><tr><th>Tên đăng nhập</th><th>Họ tên</th><th>Vai trò</th><th>Trạng thái</th><th>Sinh viên liên kết</th><th>Đăng nhập gần nhất</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="tbody">${UI.loading(7)}</tbody></table></div>
      <div class="text-muted small mt-2" id="count"></div>
    </div>`;

  const tbody = root.querySelector('#tbody');
  const find = id => state.rows.find(x => x.id == id);

  const actions = a => {
    const b = (act, icon, title, cls = 'text-primary') =>
      `<button class="btn btn-sm btn-light" data-act="${act}" data-id="${a.id}" title="${title}"><i class="bi ${icon} ${cls}"></i></button>`;
    const isSelf = a.id === user.id;
    let html = b('edit', 'bi-pencil-square', 'Chỉnh sửa');
    if (a.role === 'STAFF') html += b('buildings', 'bi-geo-alt', 'Giao khu phụ trách', 'text-success');
    if (!isSelf) {
      html += a.status === 'ACTIVE'
        ? b('lock', 'bi-lock', 'Khóa tài khoản', 'text-warning')
        : b('unlock', 'bi-unlock', 'Mở khóa tài khoản', 'text-success');
      html += b('delete', 'bi-trash', 'Xóa / khóa tài khoản', 'text-danger');
    }
    return html;
  };

  const render = () => {
    tbody.innerHTML = state.rows.map(a => `<tr>
      <td class="fw-semibold">${UI.esc(a.username)}</td>
      <td>${UI.esc(a.fullName)}</td>
      <td>${UI.badge('role', a.role)}${a.role === 'STAFF' ? `<div class="small text-muted">${state.scope[a.id] ? 'Tòa ' + UI.esc(state.scope[a.id].join(', ')) : 'Tất cả các tòa'}</div>` : ''}</td>
      <td>${UI.badge('accountStatus', a.status)}</td>
      <td>${a.studentCode ? `${UI.esc(a.studentName)} <span class="text-muted small">(${UI.esc(a.studentCode)})</span>` : '<span class="text-muted">—</span>'}</td>
      <td class="text-nowrap small text-muted">${UI.datetime(a.lastLoginAt)}</td>
      <td class="text-end text-nowrap">${actions(a)}</td></tr>`).join('') || UI.empty(7);
    root.querySelector('#count').textContent = `${state.rows.length} tài khoản`;
  };

  const load = async () => {
    tbody.innerHTML = UI.loading(7);
    try {
      [state.rows, state.scope] = await Promise.all([
        Http.get('/api/accounts', { q: state.q, role: state.role, status: state.status }),
        Http.get('/api/accounts/staff-buildings')
      ]);
      render();
    } catch (e) {
      tbody.innerHTML = UI.errorRow(7, e.message);
    }
  };

  const studentSelectHtml = (students, currentId) => `
    <select name="studentId" class="form-select">
      <option value="">-- Không liên kết --</option>
      ${students.map(s => `<option value="${s.id}" ${s.id == currentId ? 'selected' : ''}>${UI.esc(s.studentCode)} - ${UI.esc(s.fullName)}</option>`).join('')}
    </select>`;

  const wireRoleStudentToggle = (m, fixedRole) => {
    const roleEl = m.form.querySelector('select[name="role"]');
    const stuEl = m.form.querySelector('select[name="studentId"]');
    const sync = () => {
      const role = fixedRole || (roleEl ? roleEl.value : '');
      const isStu = role === 'STUDENT';
      stuEl.disabled = !isStu;
      if (!isStu) stuEl.value = '';
    };
    if (roleEl && !fixedRole) roleEl.addEventListener('change', sync);
    sync();
  };

  const openCreate = async () => {
    let students = [];
    try { students = (await Http.get('/api/students', { status: 'ACTIVE' })).filter(s => !s.accountId); }
    catch (e) { UI.toast(e.message, 'error'); return; }
    UI.modal({
      title: 'Thêm tài khoản mới', submitText: 'Tạo tài khoản',
      body: `<div class="row g-3">
        ${UI.field('Tên đăng nhập', '<input name="username" class="form-control" minlength="3" maxlength="50" required autocomplete="username">', 6)}
        ${UI.field('Mật khẩu', '<input name="password" type="password" class="form-control" minlength="8" maxlength="100" required autocomplete="new-password">', 6, 'Tối thiểu 8 ký tự, có cả chữ và số')}
        ${UI.field('Họ tên', '<input name="fullName" class="form-control" maxlength="100" required>', 6)}
        ${UI.field('Vai trò', `<select name="role" class="form-select" required>${UI.options('role', 'STAFF')}</select>`, 6)}
        ${UI.field('Liên kết hồ sơ sinh viên (chỉ cho vai trò Sinh viên)', studentSelectHtml(students, null), 12)}
      </div>`,
      onShown: m => wireRoleStudentToggle(m),
      onSubmit: async d => {
        if (!/[A-Za-z]/.test(d.password) || !/\d/.test(d.password)) throw new Error('Mật khẩu phải có cả chữ và số');
        await Http.post('/api/accounts', {
          username: d.username.trim(), password: d.password, fullName: d.fullName.trim(),
          role: d.role, studentId: d.role === 'STUDENT' && d.studentId ? Number(d.studentId) : null
        });
        UI.toast('Đã tạo tài khoản thành công');
        load();
      }
    });
  };

  const openEdit = async a => {
    let students = [];
    try { students = (await Http.get('/api/students')).filter(s => (s.status === 'ACTIVE' && !s.accountId) || s.accountId === a.id); }
    catch (e) { UI.toast(e.message, 'error'); return; }
    const isSelf = a.id === user.id;
    UI.modal({
      title: `Cập nhật tài khoản ${a.username}`,
      body: `<div class="row g-3">
        ${UI.field('Họ tên', `<input name="fullName" class="form-control" maxlength="100" value="${UI.esc(a.fullName)}" required>`, 12)}
        ${UI.field('Vai trò', `<select name="role" class="form-select" ${isSelf ? 'disabled' : ''}>${UI.options('role', a.role)}</select>`, 6)}
        ${UI.field('Trạng thái', `<select name="status" class="form-select" ${isSelf ? 'disabled' : ''}>${UI.options('accountStatus', a.status)}</select>`, 6)}
        ${UI.field('Đặt lại mật khẩu mới (để trống nếu giữ nguyên)', '<input name="newPassword" type="password" class="form-control" minlength="8" maxlength="100" autocomplete="new-password">', 12, 'Nếu đặt lại: tối thiểu 8 ký tự, có cả chữ và số')}
        ${UI.field('Sinh viên liên kết (chỉ cho vai trò Sinh viên)', studentSelectHtml(students, a.studentId), 12)}
      </div>`,
      onShown: m => wireRoleStudentToggle(m, isSelf ? a.role : null),
      onSubmit: async d => {
        if (d.newPassword && (!/[A-Za-z]/.test(d.newPassword) || !/\d/.test(d.newPassword))) {
          throw new Error('Mật khẩu mới phải có cả chữ và số');
        }
        const role = isSelf ? a.role : d.role;
        await Http.put(`/api/accounts/${a.id}`, {
          fullName: d.fullName.trim(),
          role,
          status: isSelf ? a.status : d.status,
          newPassword: d.newPassword || null,
          studentId: role === 'STUDENT' && d.studentId ? Number(d.studentId) : null
        });
        UI.toast('Đã cập nhật tài khoản');
        load();
      }
    });
  };

  const toggleStatus = async (a, status) => {
    try {
      await Http.post(`/api/accounts/${a.id}/status`, { status });
      UI.toast(status === 'LOCKED' ? `Đã khóa tài khoản ${a.username}` : `Đã mở khóa tài khoản ${a.username}`);
      load();
    } catch (e) { UI.toast(e.message, 'error'); }
  };

  const confirmDelete = a => UI.modal({
    title: `Xóa tài khoản ${a.username}`, submitText: 'Xác nhận', submitClass: 'btn-danger',
    body: `<p class="mb-0">Bạn chắc chắn muốn xóa tài khoản <b>${UI.esc(a.username)}</b>? Nếu tài khoản đã có dữ liệu nghiệp vụ, hệ thống sẽ chuyển sang trạng thái khóa (LOCKED).</p>`,
    onSubmit: async () => {
      const r = await Http.del(`/api/accounts/${a.id}`);
      UI.toast(r.message);
      load();
    }
  });

  const openBuildings = async a => {
    let all = [];
    try { all = await Http.get('/api/accounts/buildings'); } catch (e) { UI.toast(e.message, 'error'); return; }
    const mine = state.scope[a.id] || [];
    UI.modal({
      title: `Khu phụ trách của ${a.fullName}`, submitText: 'Lưu',
      body: `<p class="small text-muted">Nhân viên chỉ thấy và thao tác phòng, phân phòng, hợp đồng, hóa đơn, điện nước, sự cố thuộc các tòa được chọn.
        Không chọn tòa nào = phụ trách <b>tất cả các tòa</b>.</p>
        <div class="d-flex flex-wrap gap-3">${all.map(b => `<div class="form-check">
          <input class="form-check-input" type="checkbox" name="b_${UI.esc(b)}" id="b_${UI.esc(b)}" ${mine.includes(b) ? 'checked' : ''}>
          <label class="form-check-label fw-semibold" for="b_${UI.esc(b)}">Tòa ${UI.esc(b)}</label></div>`).join('')}</div>`,
      onSubmit: async d => {
        const buildings = Object.keys(d).filter(k => k.startsWith('b_')).map(k => k.slice(2));
        await Http.put(`/api/accounts/${a.id}/buildings`, { buildings });
        UI.toast('Đã cập nhật khu phụ trách');
        load();
      }
    });
  };

  tbody.addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (!b) return;
    const a = find(b.dataset.id);
    if (b.dataset.act === 'edit') openEdit(a);
    else if (b.dataset.act === 'lock') toggleStatus(a, 'LOCKED');
    else if (b.dataset.act === 'unlock') toggleStatus(a, 'ACTIVE');
    else if (b.dataset.act === 'delete') confirmDelete(a);
    else if (b.dataset.act === 'buildings') openBuildings(a);
  });

  root.querySelector('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); load(); });
  root.querySelector('#fRole').onchange = e => { state.role = e.target.value; load(); };
  root.querySelector('#fStatus').onchange = e => { state.status = e.target.value; load(); };
  root.querySelector('#btnAdd').onclick = openCreate;
  load();
})();
