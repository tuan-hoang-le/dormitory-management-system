(() => {
  const user = Layout.mount('staff', 'Quản lý nhân viên');
  if (!user) return;
  const root = document.getElementById('content');
  const state = { data: null, allBuildings: [] };

  root.innerHTML = `
    <div class="row g-3 mb-3" id="coverage"></div>
    <div class="card-x">
      <div class="d-flex flex-wrap gap-2 justify-content-between align-items-center mb-3">
        <div>
          <h6 class="fw-bold mb-0">Danh sách nhân viên</h6>
          <div class="small text-muted">Phân tòa phụ trách, giao sự cố và theo dõi khối lượng việc. Nhân viên không được giao tòa nào sẽ phụ trách tất cả các tòa.</div>
        </div>
        <button class="btn btn-primary" id="btnAdd"><i class="bi bi-person-plus me-1"></i>Thêm nhân viên</button>
      </div>
      <div class="table-responsive"><table class="table table-x align-middle">
        <thead><tr><th>Nhân viên</th><th>Tòa phụ trách</th><th class="text-center">Đang xử lý</th><th class="text-center">Xong tháng này</th>
          <th class="text-center">Đề xuất chờ</th><th>Đăng nhập gần nhất</th><th>Trạng thái</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="tbody">${UI.loading(8)}</tbody></table></div>
    </div>`;

  const tbody = root.querySelector('#tbody');
  const find = id => state.data.staff.find(s => s.id == id);
  const covers = (s, building) => !s.buildings.length || s.buildings.includes(building);
  const assignable = s => state.data.pendingRequests.filter(r => covers(s, r.building));

  const renderCoverage = () => {
    root.querySelector('#coverage').innerHTML = state.data.buildings.map(b => `
      <div class="col-md-4 col-xl-3"><div class="card-x h-100">
        <div class="d-flex justify-content-between align-items-start">
          <div><div class="small text-muted">Tòa</div><div class="fs-4 fw-bold">${UI.esc(b.building)}</div></div>
          <span class="badge ${b.pendingRequests ? 'text-bg-warning' : 'text-bg-light'}">${b.pendingRequests} sự cố chờ</span>
        </div>
        <div class="small text-muted mb-1">${b.rooms} phòng</div>
        <div class="small">${b.dedicatedStaff.length
          ? '<i class="bi bi-person-check text-success me-1"></i>' + b.dedicatedStaff.map(UI.esc).join(', ')
          : '<span class="text-danger"><i class="bi bi-exclamation-circle me-1"></i>Chưa có nhân viên riêng</span>'}</div>
      </div></div>`).join('');
  };

  const render = () => {
    tbody.innerHTML = state.data.staff.map(s => {
      const tasks = assignable(s).length;
      const b = (act, icon, title, cls = 'text-primary', extra = '') =>
        `<button class="btn btn-sm btn-light position-relative" data-act="${act}" data-id="${s.id}" title="${title}"><i class="bi ${icon} ${cls}"></i>${extra}</button>`;
      const active = s.status === 'ACTIVE';
      return `<tr class="${active ? '' : 'opacity-50'}">
        <td><div class="fw-semibold">${UI.esc(s.fullName)}</div><div class="small text-muted">${UI.esc(s.username)}${s.position ? ' · ' + UI.esc(s.position) : ''}${s.phoneNumber ? `<br><i class="bi bi-telephone"></i> ${UI.esc(s.phoneNumber)}` : ''}</div></td>
        <td>${s.buildings.length ? s.buildings.map(x => `<span class="badge-s b-blue me-1">Tòa ${UI.esc(x)}</span>`).join('') : '<span class="small text-muted">Tất cả các tòa</span>'}</td>
        <td class="text-center">${s.inProgressRequests ? `<a href="requests.html" class="fw-semibold">${s.inProgressRequests}</a>` : '0'}</td>
        <td class="text-center">${s.resolvedThisMonth}</td>
        <td class="text-center">${s.pendingApprovals ? `<a href="approvals.html" class="fw-semibold text-warning">${s.pendingApprovals}</a>` : '0'}</td>
        <td class="small text-muted text-nowrap">${UI.datetime(s.lastLoginAt)}</td>
        <td>${UI.badge('accountStatus', s.status)}</td>
        <td class="text-end text-nowrap">
          ${b('buildings', 'bi-geo-alt', 'Phân tòa phụ trách', 'text-success')}
          ${active ? b('assign', 'bi-person-gear', 'Giao sự cố đang chờ', 'text-primary', tasks ? `<span class="notif-badge" style="top:-6px;right:-6px">${tasks}</span>` : '') : ''}
          ${b('password', 'bi-key', 'Đặt lại mật khẩu', 'text-secondary')}
          ${active ? b('lock', 'bi-lock', 'Khóa tài khoản', 'text-warning') : b('unlock', 'bi-unlock', 'Mở khóa', 'text-success')}
        </td></tr>`;
    }).join('') || UI.empty(8, 'Chưa có nhân viên nào');
  };

  const load = async () => {
    try {
      [state.data, state.allBuildings] = await Promise.all([Http.get('/api/staff-members'), Http.get('/api/accounts/buildings')]);
      renderCoverage();
      render();
    } catch (e) {
      tbody.innerHTML = UI.errorRow(8, e.message);
    }
  };

  const buildingChecks = selected => `<div class="d-flex flex-wrap gap-3">${state.allBuildings.map(b => `<div class="form-check">
      <input class="form-check-input" type="checkbox" name="b_${UI.esc(b)}" id="b_${UI.esc(b)}" ${selected.includes(b) ? 'checked' : ''}>
      <label class="form-check-label fw-semibold" for="b_${UI.esc(b)}">Tòa ${UI.esc(b)}</label></div>`).join('')}</div>
    <div class="form-text">Không chọn tòa nào = phụ trách tất cả các tòa.</div>`;
  const pickedBuildings = d => Object.keys(d).filter(k => k.startsWith('b_')).map(k => k.slice(2));

  const openCreate = () => UI.modal({
    title: 'Thêm nhân viên', submitText: 'Tạo nhân viên',
    body: `<div class="row g-3">
      ${UI.field('Họ tên', '<input name="fullName" class="form-control" maxlength="100" required>', 12)}
      ${UI.field('Tên đăng nhập', '<input name="username" class="form-control" minlength="3" maxlength="50" pattern="[a-z0-9]+" required autocomplete="off" autocapitalize="none">', 6, 'Chỉ gồm chữ cái thường không dấu (a-z) và số, từ 3 ký tự')}
      ${UI.field('Mật khẩu ban đầu', '<input name="password" type="password" class="form-control" minlength="6" maxlength="100" required autocomplete="new-password">', 6)}
      ${UI.field('Số điện thoại', '<input name="phoneNumber" class="form-control" maxlength="20">', 6)}
      ${UI.field('Chức vụ', '<input name="position" class="form-control" maxlength="100" placeholder="VD: Cán bộ tòa A">', 6)}
      <div class="col-12"><label class="form-label">Tòa phụ trách</label>${buildingChecks([])}</div>
    </div>`,
    onSubmit: async d => {
      const acc = await Http.post('/api/accounts', { username: d.username.trim(), password: d.password, fullName: d.fullName.trim(), role: 'STAFF', studentId: null, phoneNumber: d.phoneNumber || null, position: d.position || null });
      const buildings = pickedBuildings(d);
      if (buildings.length) await Http.put(`/api/accounts/${acc.id}/buildings`, { buildings });
      UI.toast(`Đã tạo nhân viên ${acc.fullName}`);
      load();
    }
  });

  const openBuildings = s => UI.modal({
    title: `Phân tòa cho ${s.fullName}`, submitText: 'Lưu',
    body: `<p class="small text-muted">Nhân viên chỉ thấy và thao tác phòng, phân phòng, hợp đồng, hóa đơn, điện nước, sự cố thuộc các tòa được chọn.
      Nhân viên sẽ nhận thông báo về thay đổi này.</p>${buildingChecks(s.buildings)}`,
    onSubmit: async d => {
      await Http.put(`/api/accounts/${s.id}/buildings`, { buildings: pickedBuildings(d) });
      UI.toast('Đã cập nhật khu phụ trách');
      load();
    }
  });

  const openAssign = s => {
    const list = assignable(s);
    if (!list.length) { UI.toast(`Không có sự cố nào đang chờ trong khu ${s.fullName} phụ trách`, 'info'); return; }
    UI.modal({
      title: `Giao sự cố cho ${s.fullName}`, submitText: 'Giao việc', size: 'modal-lg',
      body: `<div class="row g-3">
        <div class="col-12"><div class="list-group">${list.map((r, i) => `
          <label class="list-group-item d-flex gap-3 align-items-start">
            <input class="form-check-input mt-1" type="radio" name="requestId" value="${r.id}" ${i === 0 ? 'checked' : ''} required>
            <span class="flex-grow-1"><span class="fw-semibold">${UI.esc(r.title)}</span>
              <span class="d-block small text-muted">${UI.esc(r.requestCode)} · Phòng ${UI.esc(r.roomCode)} (tòa ${UI.esc(r.building)}) · ${UI.datetime(r.createdAt)}</span></span>
          </label>`).join('')}</div></div>
        ${UI.field('Mức độ ưu tiên', `<select name="priority" class="form-select">${UI.options('priority', 'MEDIUM')}</select>`, 4)}
        ${UI.field('Ghi chú cho nhân viên', '<input name="note" class="form-control" maxlength="2000">', 8)}
      </div>`,
      onSubmit: async d => {
        await Http.post(`/api/maintenance-requests/${d.requestId}/accept`, { priority: d.priority, assignedTo: s.id, note: d.note || null });
        UI.toast(`Đã giao việc cho ${s.fullName}`);
        load();
      }
    });
  };

  const openPassword = s => UI.modal({
    title: `Đặt lại mật khẩu cho ${s.fullName}`, submitText: 'Đặt lại',
    body: UI.field('Mật khẩu mới', '<input name="newPassword" type="password" class="form-control" minlength="6" maxlength="100" required autocomplete="new-password">'),
    onSubmit: async d => {
      await Http.put(`/api/accounts/${s.id}`, { fullName: s.fullName, role: 'STAFF', status: s.status, newPassword: d.newPassword, studentId: null, phoneNumber: s.phoneNumber, position: s.position });
      UI.toast('Đã đặt lại mật khẩu');
    }
  });

  const setStatus = async (s, status) => {
    try {
      await Http.post(`/api/accounts/${s.id}/status`, { status });
      UI.toast(status === 'LOCKED' ? `Đã khóa ${s.fullName}` : `Đã mở khóa ${s.fullName}`);
      load();
    } catch (e) { UI.toast(e.message, 'error'); }
  };

  tbody.addEventListener('click', e => {
    const btn = e.target.closest('[data-act]');
    if (!btn) return;
    const s = find(btn.dataset.id);
    ({
      buildings: openBuildings, assign: openAssign, password: openPassword,
      lock: x => setStatus(x, 'LOCKED'), unlock: x => setStatus(x, 'ACTIVE')
    })[btn.dataset.act](s);
  });
  root.querySelector('#btnAdd').onclick = openCreate;
  load();
})();
