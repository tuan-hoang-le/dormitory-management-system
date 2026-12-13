(() => {
  const user = Layout.mount('students', 'Quản lý sinh viên');
  if (!user) return;
  const root = document.getElementById('content');
  if (user.role === 'student') {
    root.innerHTML = '<div class="alert alert-warning">Bạn không có quyền xem danh sách sinh viên.</div>';
    return;
  }

  const state = { q: DeepLink.take('q') || '', status: '', residentsOnly: false, roomId: '', rows: [], rooms: [] };
  root.innerHTML = `
    <div class="card-x">
      <div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
        <div class="d-flex flex-wrap gap-2 align-items-center">
          <div class="input-group" style="max-width:280px">
            <span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" aria-label="Tìm kiếm sinh viên" placeholder="Mã SV, họ tên, SĐT, lớp...">
          </div>
          <select id="fStatus" class="form-select" aria-label="Lọc trạng thái hồ sơ" style="width:auto">${UI.options('studentStatus', '', 'Tất cả trạng thái')}</select>
          <select id="fRoom" class="form-select" aria-label="Lọc theo phòng" style="width:auto"><option value="">Tất cả phòng</option></select>
          <div class="form-check ms-1">
            <input class="form-check-input" type="checkbox" id="fResiding">
            <label class="form-check-label" for="fResiding">Đang ở KTX</label>
          </div>
        </div>
        <button class="btn btn-primary" id="btnAdd"><i class="bi bi-plus-lg me-1"></i>Thêm sinh viên</button>
      </div>
      <div class="table-responsive"><table class="table table-x">
        <thead><tr><th>Mã SV</th><th>Họ tên</th><th>Giới tính</th><th>Lớp / Khoa</th><th>Liên hệ</th><th>Phòng đang ở</th><th>Trạng thái</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="tbody">${UI.loading(8)}</tbody></table></div>
      <div class="text-muted small mt-2" id="count"></div>
    </div>`;

  const tbody = root.querySelector('#tbody');
  const find = id => state.rows.find(s => s.id == id);

  const render = () => {
    tbody.innerHTML = state.rows.map(s => `<tr>
      <td class="fw-semibold">${UI.esc(s.studentCode)}</td>
      <td>${UI.esc(s.fullName)}${s.username ? `<div class="small text-muted">@${UI.esc(s.username)}</div>` : ''}</td>
      <td>${UI.esc(s.gender || '—')}</td>
      <td>${UI.esc(s.className || '—')}<div class="small text-muted">${UI.esc(s.faculty || '')}</div></td>
      <td>${UI.esc(s.phoneNumber || '—')}<div class="small text-muted">${UI.esc(s.email || '')}</div></td>
      <td>${s.roomCode ? `<span class="badge-s b-blue">${UI.esc(s.roomCode)}</span><div class="small text-muted">Từ ${UI.date(s.checkInDate)}</div>` : '<span class="text-muted">Chưa phân phòng</span>'}</td>
      <td>${UI.badge('studentStatus', s.status)}</td>
      <td class="text-end text-nowrap">
        <button class="btn btn-sm btn-light" data-act="view" data-id="${s.id}" title="Chi tiết"><i class="bi bi-eye text-primary"></i></button>
        <button class="btn btn-sm btn-light" data-act="edit" data-id="${s.id}" title="Chỉnh sửa"><i class="bi bi-pencil-square text-primary"></i></button>
        <button class="btn btn-sm btn-light" data-act="delete" data-id="${s.id}" title="Xóa"><i class="bi bi-trash text-danger"></i></button>
      </td></tr>`).join('') || UI.empty(8);
    root.querySelector('#count').textContent = `${state.rows.length} sinh viên`;
  };

  const load = async () => {
    tbody.innerHTML = UI.loading(8);
    try {
      const url = state.residentsOnly ? '/api/students/residents' : '/api/students';
      state.rows = await Http.get(url, { q: state.q, status: state.residentsOnly ? '' : state.status, roomId: state.roomId });
      render();
    } catch (e) {
      tbody.innerHTML = UI.errorRow(8, e.message);
    }
  };

  const formFields = (s = {}, isCreate = false) => `<div class="row g-3">
    ${UI.field('Mã sinh viên', `<input name="studentCode" class="form-control" maxlength="20" value="${UI.esc(s.studentCode || '')}" required>`, 4)}
    ${UI.field('Họ và tên', `<input name="fullName" class="form-control" maxlength="100" value="${UI.esc(s.fullName || '')}" required>`, 8)}
    ${UI.field('Ngày sinh', `<input name="dateOfBirth" type="date" class="form-control" value="${UI.esc(s.dateOfBirth || '')}">`, 4)}
    ${UI.field('Giới tính', `<select name="gender" class="form-select"><option value="Nam" ${s.gender === 'Nam' ? 'selected' : ''}>Nam</option><option value="Nữ" ${s.gender === 'Nữ' ? 'selected' : ''}>Nữ</option></select>`, 4)}
    ${UI.field('Số điện thoại', `<input name="phoneNumber" class="form-control" maxlength="20" value="${UI.esc(s.phoneNumber || '')}">`, 4)}
    ${UI.field('Email', `<input name="email" type="email" class="form-control" maxlength="100" value="${UI.esc(s.email || '')}">`, 6)}
    ${UI.field('Lớp', `<input name="className" class="form-control" maxlength="50" value="${UI.esc(s.className || '')}">`, 3)}
    ${UI.field('Khoa', `<input name="faculty" class="form-control" maxlength="100" value="${UI.esc(s.faculty || '')}">`, 3)}
    ${UI.field('Địa chỉ thường trú', `<input name="address" class="form-control" maxlength="255" value="${UI.esc(s.address || '')}">`, isCreate ? 12 : 8)}
    ${isCreate
      ? `<div class="col-12"><div class="form-check"><input class="form-check-input" type="checkbox" name="createAccount" id="chkAcc" checked>
           <label class="form-check-label" for="chkAcc">Tự động tạo tài khoản đăng nhập cho sinh viên (username = mã SV viết thường, mật khẩu mặc định Ktx12345)</label></div></div>`
      : UI.field('Trạng thái hồ sơ', `<select name="status" class="form-select">${UI.options('studentStatus', s.status)}</select>`, 4)}
  </div>`;

  const openCreate = () => UI.modal({
    title: 'Thêm sinh viên mới', submitText: 'Thêm sinh viên', size: 'modal-lg',
    body: formFields({ gender: 'Nam' }, true),
    onSubmit: async d => {
      await Http.post('/api/students', {
        studentCode: d.studentCode.trim(), fullName: d.fullName.trim(),
        dateOfBirth: d.dateOfBirth || null, gender: d.gender || null,
        phoneNumber: d.phoneNumber || null, email: d.email || null,
        className: d.className || null, faculty: d.faculty || null, address: d.address || null,
        createAccount: d.createAccount === 'on'
      });
      UI.toast('Đã thêm sinh viên thành công');
      load();
    }
  });

  const openEdit = s => UI.modal({
    title: `Cập nhật sinh viên ${s.studentCode}`, size: 'modal-lg',
    body: formFields(s, false),
    onSubmit: async d => {
      await Http.put(`/api/students/${s.id}`, {
        studentCode: d.studentCode.trim(), fullName: d.fullName.trim(),
        dateOfBirth: d.dateOfBirth || null, gender: d.gender || null,
        phoneNumber: d.phoneNumber || null, email: d.email || null,
        className: d.className || null, faculty: d.faculty || null,
        address: d.address || null, status: d.status
      });
      UI.toast('Đã cập nhật thông tin sinh viên');
      load();
    }
  });

  const openDetail = s => UI.modal({
    title: `Hồ sơ sinh viên ${s.studentCode}`, size: 'modal-lg',
    body: `<div class="row g-3">
      <div class="col-md-6"><div class="small text-muted">Họ tên</div><div class="fw-semibold">${UI.esc(s.fullName)}</div></div>
      <div class="col-md-3"><div class="small text-muted">Giới tính</div>${UI.esc(s.gender || '—')}</div>
      <div class="col-md-3"><div class="small text-muted">Ngày sinh</div>${UI.date(s.dateOfBirth)}</div>
      <div class="col-md-4"><div class="small text-muted">Lớp</div>${UI.esc(s.className || '—')}</div>
      <div class="col-md-4"><div class="small text-muted">Khoa</div>${UI.esc(s.faculty || '—')}</div>
      <div class="col-md-4"><div class="small text-muted">Trạng thái</div>${UI.badge('studentStatus', s.status)}</div>
      <div class="col-md-6"><div class="small text-muted">Điện thoại</div>${UI.esc(s.phoneNumber || '—')}</div>
      <div class="col-md-6"><div class="small text-muted">Email</div>${UI.esc(s.email || '—')}</div>
      <div class="col-12"><div class="small text-muted">Địa chỉ</div>${UI.esc(s.address || '—')}</div>
      <div class="col-md-6"><div class="small text-muted">Tài khoản liên kết</div>${UI.esc(s.username || 'Chưa có')}</div>
      <div class="col-md-6"><div class="small text-muted">Phòng đang ở</div>${s.roomCode ? `<b>${UI.esc(s.roomCode)}</b> (từ ${UI.date(s.checkInDate)})` : 'Chưa phân phòng'}</div>
    </div>`
  });

  const confirmDelete = s => UI.modal({
    title: `Xóa sinh viên ${s.studentCode}`, submitText: 'Xác nhận xóa', submitClass: 'btn-danger',
    body: `<p class="mb-0">Xóa hồ sơ <b>${UI.esc(s.fullName)}</b> (${UI.esc(s.studentCode)})? Nếu sinh viên có lịch sử cư trú, hợp đồng hoặc thanh toán, hệ thống sẽ chuyển sang trạng thái ngừng hoạt động (INACTIVE) thay vì xóa vĩnh viễn.</p>`,
    onSubmit: async () => {
      const r = await Http.del(`/api/students/${s.id}`);
      UI.toast(r.message);
      load();
    }
  });

  tbody.addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (!b) return;
    const s = find(b.dataset.id);
    if (b.dataset.act === 'view') openDetail(s);
    else if (b.dataset.act === 'edit') openEdit(s);
    else if (b.dataset.act === 'delete') confirmDelete(s);
  });

  root.querySelector('#fQ').value = state.q;
  root.querySelector('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); load(); });
  root.querySelector('#fStatus').onchange = e => { state.status = e.target.value; load(); };
  root.querySelector('#fRoom').onchange = e => { state.roomId = e.target.value; load(); };
  root.querySelector('#fResiding').onchange = e => { state.residentsOnly = e.target.checked; load(); };
  root.querySelector('#btnAdd').onclick = openCreate;

  Http.get('/api/lookups/rooms').then(rooms => {
    const sel = root.querySelector('#fRoom');
    sel.innerHTML = '<option value="">Tất cả phòng</option>' + rooms.map(r => `<option value="${r.id}">${UI.esc(r.roomCode)}</option>`).join('');
  }).catch(() => {});
  load();
})();
