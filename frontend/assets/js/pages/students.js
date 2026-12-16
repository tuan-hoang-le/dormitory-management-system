(() => {
  const user = Layout.mount('students', 'Quản lý sinh viên');
  if (!user) return;
  const root = document.getElementById('content');
  if (user.role === 'student') {
    root.innerHTML = '<div class="alert alert-warning">Bạn không có quyền xem danh sách sinh viên.</div>';
    return;
  }

  const canManage = can('students.manage');
  const state = { q: DeepLink.take('q') || '', status: '', residing: '', building: '' };
  root.innerHTML = `
    <div class="card-x">
      <div class="d-flex flex-wrap gap-2 mb-3" id="rTabs"></div>
      <div class="toolbar mb-3">
        <div class="filters">
          <div class="input-group search-box">
            <span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" placeholder="Mã SV, họ tên, SĐT, lớp..." autocomplete="off">
            <button class="btn btn-outline-secondary d-none" id="fQClear" title="Xóa tìm kiếm"><i class="bi bi-x-lg"></i></button>
          </div>
          <select id="fStatus" class="form-select" style="width:auto">${UI.options('studentStatus', '', 'Tất cả trạng thái')}</select>
          <select id="fBuilding" class="form-select" style="width:auto"><option value="">Tất cả tòa</option></select>
        </div>
        ${canManage ? '<button class="btn btn-primary" id="btnAdd"><i class="bi bi-plus-lg me-1"></i>Thêm sinh viên</button>' : ''}
      </div>
      <div class="table-responsive il-scroll" id="scroller"><table class="table table-x">
        <thead><tr><th>Mã SV</th><th>Họ tên</th><th>Giới tính</th><th>Lớp / Khoa</th><th>Liên hệ</th><th>Phòng đang ở</th><th>Trạng thái</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="tbody"></tbody></table></div>
      <div class="d-flex flex-wrap justify-content-between align-items-center mt-3 gap-2">
        <div class="text-muted small" id="count"></div>
        <nav><ul class="pagination pagination-sm mb-0" id="pager"></ul></nav>
      </div>
    </div>`;

  const tbody = root.querySelector('#tbody');

  const rowHtml = s => `<tr data-row-id="${s.id}" class="il-row-enter">
      <td class="fw-semibold">${UI.esc(s.studentCode)}</td>
      <td>${UI.esc(s.fullName)} ${priorityBadge(s.priorityGroup, s.priorityLabel)}${s.username ? `<div class="small text-muted">@${UI.esc(s.username)}</div>` : ''}</td>
      <td>${UI.esc(s.gender || '—')}</td>
      <td>${UI.esc(s.className || '—')}<div class="small text-muted">${UI.esc(s.faculty || '')}</div></td>
      <td>${UI.esc(s.phoneNumber || '—')}<div class="small text-muted">${UI.esc(s.email || '')}</div></td>
      <td>${s.roomCode ? `<span class="badge-s b-blue">${UI.esc(s.roomCode)}</span><div class="small text-muted">Từ ${UI.date(s.checkInDate)}</div>` : '<span class="text-muted">Chưa phân phòng</span>'}</td>
      <td>${UI.badge('studentStatus', s.status)}</td>
      <td class="text-end text-nowrap">
        <button class="btn btn-sm btn-light" data-act="view" data-id="${s.id}" title="Chi tiết"><i class="bi bi-eye text-primary"></i></button>
        ${canManage ? `<button class="btn btn-sm btn-light" data-act="edit" data-id="${s.id}" title="Chỉnh sửa"><i class="bi bi-pencil-square text-primary"></i></button>
        <button class="btn btn-sm btn-light" data-act="delete" data-id="${s.id}" title="Xóa"><i class="bi bi-trash text-danger"></i></button>` : ''}
      </td></tr>`;

  const skeletonRow = () => `<tr data-sk>
      <td><span class="sk" style="width:56px"></span></td>
      <td><span class="sk" style="width:${55 + Math.random() * 35 | 0}%"></span><br><span class="sk mt-2" style="width:40%;height:9px"></span></td>
      <td><span class="sk" style="width:30px"></span></td>
      <td><span class="sk" style="width:70%"></span><br><span class="sk mt-2" style="width:50%;height:9px"></span></td>
      <td><span class="sk" style="width:80%"></span><br><span class="sk mt-2" style="width:90%;height:9px"></span></td>
      <td><span class="sk sk-pill"></span></td><td><span class="sk sk-pill"></span></td>
      <td class="text-end"><span class="sk" style="width:${canManage ? 100 : 32}px"></span></td></tr>`;

  const renderTabs = sum => {
    const f = n => Number(n || 0).toLocaleString('vi-VN');
    const tab = (v, label, n) => `<button class="btn btn-sm ${state.residing === v ? 'btn-primary' : 'btn-outline-primary'}" data-r="${v}">${label} <span class="badge ${state.residing === v ? 'text-bg-light' : 'text-bg-primary'} ms-1">${f(n)}</span></button>`;
    root.querySelector('#rTabs').innerHTML = tab('', 'Tất cả', sum.all) + tab('true', 'Đang ở KTX', sum.residing) + tab('false', 'Chưa có phòng', sum.notResiding);
  };

  const paged = PagedList.create({
    scroller: root.querySelector('#scroller'), body: tbody, pager: root.querySelector('#pager'), count: root.querySelector('#count'),
    cols: 8, size: 100, rowHeight: 62, unit: 'sinh viên', emptyText: 'Không có sinh viên phù hợp',
    row: rowHtml, skeleton: skeletonRow,
    fetch: (offset, limit) => Http.get('/api/students/page', { q: state.q, status: state.status, residing: state.residing, building: state.building, offset, limit }),
    onSummary: renderTabs
  });
  const load = () => paged.reload();
  const find = id => paged.find(id);
  const refreshRow = async id => { try { paged.replace(Number(id), await Http.get(`/api/students/${id}`)); } catch (e) { paged.reload(true); } };

  const formFields = (s = {}, isCreate = false) => `<div class="row g-3">
    ${UI.field('Mã sinh viên', `<input name="studentCode" class="form-control" maxlength="20" value="${UI.esc(s.studentCode || '')}" required>`, 4)}
    ${UI.field('Họ và tên', `<input name="fullName" class="form-control" maxlength="100" value="${UI.esc(s.fullName || '')}" required>`, 8)}
    ${UI.field('Ngày sinh', `<input name="dateOfBirth" type="date" class="form-control" value="${UI.esc(s.dateOfBirth || '')}">`, 4)}
    ${UI.field('Giới tính', `<select name="gender" class="form-select"><option value="Nam" ${s.gender === 'Nam' ? 'selected' : ''}>Nam</option><option value="Nữ" ${s.gender === 'Nữ' ? 'selected' : ''}>Nữ</option></select>`, 4)}
    ${UI.field('Số điện thoại', `<input name="phoneNumber" class="form-control" maxlength="20" value="${UI.esc(s.phoneNumber || '')}">`, 4)}
    ${UI.field('Email', `<input name="email" type="email" class="form-control" maxlength="100" value="${UI.esc(s.email || '')}">`, 6)}
    ${UI.field('Lớp', `<input name="className" class="form-control" maxlength="50" value="${UI.esc(s.className || '')}">`, 3)}
    ${UI.field('Khoa', `<input name="faculty" class="form-control" maxlength="100" value="${UI.esc(s.faculty || '')}">`, 3)}
    ${UI.field('Địa chỉ thường trú', `<input name="address" class="form-control" maxlength="255" value="${UI.esc(s.address || '')}">`, 6)}
    ${UI.field('Quê quán', `<input name="hometown" class="form-control" maxlength="255" value="${UI.esc(s.hometown || '')}">`, 6)}
    ${UI.field('Dân tộc', `<input name="ethnicity" class="form-control" maxlength="50" value="${UI.esc(s.ethnicity || '')}" placeholder="VD: Kinh">`, 4)}
    ${UI.field('Số CMND/CCCD', `<input name="idNumber" class="form-control" pattern="\\d{9}|\\d{12}" maxlength="12" value="${UI.esc(s.idNumber || '')}">`, 4)}
    ${UI.field('Diện ưu tiên', `<select name="priorityGroup" class="form-select">${priorityOptions(s.priorityGroup)}</select>`, isCreate ? 12 : 8, 'Diện đặt tại đây chỉ dùng để xét chỗ ở. Muốn giảm tiền phòng, sinh viên phải gửi minh chứng và được xác nhận.')}
    ${isCreate
      ? `<div class="col-12"><div class="form-check"><input class="form-check-input" type="checkbox" name="createAccount" id="chkAcc" checked>
           <label class="form-check-label" for="chkAcc">Tự động tạo tài khoản đăng nhập cho sinh viên (tên đăng nhập = mã SV viết thường, bỏ ký tự đặc biệt; mật khẩu mặc định 123456)</label></div></div>`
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
        hometown: d.hometown || null, ethnicity: d.ethnicity || null, idNumber: d.idNumber || null, priorityGroup: d.priorityGroup || null,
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
        address: d.address || null, status: d.status,
        hometown: d.hometown || null, ethnicity: d.ethnicity || null, idNumber: d.idNumber || null, priorityGroup: d.priorityGroup || null
      });
      UI.toast('Đã cập nhật thông tin sinh viên');
      refreshRow(s.id);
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
      <div class="col-md-6"><div class="small text-muted">Địa chỉ</div>${UI.esc(s.address || '—')}</div>
      <div class="col-md-6"><div class="small text-muted">Quê quán</div>${UI.esc(s.hometown || '—')}</div>
      <div class="col-md-3"><div class="small text-muted">Dân tộc</div>${UI.esc(s.ethnicity || '—')}</div>
      <div class="col-md-3"><div class="small text-muted">CMND/CCCD</div>${UI.esc(s.idNumber || '—')}</div>
      <div class="col-md-6"><div class="small text-muted">Diện ưu tiên</div>${s.priorityLabel ? UI.esc(s.priorityLabel) : 'Không'}<div class="small" data-proofs></div></div>
      <div class="col-md-6"><div class="small text-muted">Tài khoản liên kết</div>${UI.esc(s.username || 'Chưa có')}</div>
      <div class="col-md-6"><div class="small text-muted">Phòng đang ở</div>${s.roomCode ? `<b>${UI.esc(s.roomCode)}</b> (từ ${UI.date(s.checkInDate)})` : 'Chưa phân phòng'}</div>
    </div>`,
    onShown: api => Http.get('/api/priority-requests', { studentId: s.id }).then(rows => {
      const approved = rows.find(r => r.status === 'APPROVED' && r.priorityGroup === s.priorityGroup);
      const pending = rows.find(r => r.status === 'PENDING');
      api.el.querySelector('[data-proofs]').innerHTML =
        (approved ? `<div class="text-break">Minh chứng: ${Priority.fileLink(approved)}</div>` : s.priorityGroup ? '<div class="text-danger">Chưa có minh chứng được xác nhận nên chưa giảm tiền phòng</div>' : '')
        + (pending ? `<div><a href="approvals.html?priority=${pending.id}">Có minh chứng đang chờ kiểm tra</a></div>` : '');
    }).catch(() => { })
  });

  const confirmDelete = s => UI.modal({
    title: `Xóa sinh viên ${s.studentCode}`, submitText: 'Xác nhận xóa', submitClass: 'btn-danger',
    body: `<p class="mb-0">Xóa hồ sơ <b>${UI.esc(s.fullName)}</b> (${UI.esc(s.studentCode)})? Nếu sinh viên có lịch sử cư trú, hợp đồng hoặc thanh toán, hệ thống sẽ chuyển sang trạng thái ngừng hoạt động (INACTIVE) thay vì xóa vĩnh viễn.</p>`,
    onSubmit: async () => {
      const r = await Http.del(`/api/students/${s.id}`);
      UI.toast(r.message);
      paged.reload(true);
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

  const fQ = root.querySelector('#fQ');
  fQ.value = state.q;
  root.querySelector('#fQClear').classList.toggle('d-none', !state.q);
  fQ.oninput = UI.debounce(() => { state.q = fQ.value.trim(); root.querySelector('#fQClear').classList.toggle('d-none', !state.q); load(); }, 350);
  root.querySelector('#fQClear').onclick = () => { fQ.value = ''; fQ.dispatchEvent(new Event('input')); fQ.focus(); };
  root.querySelector('#fStatus').onchange = e => { state.status = e.target.value; load(); };
  root.querySelector('#fBuilding').onchange = e => { state.building = e.target.value; load(); };
  root.querySelector('#rTabs').onclick = e => { const b = e.target.closest('[data-r]'); if (b) { state.residing = b.dataset.r; load(); } };
  if (canManage) root.querySelector('#btnAdd').onclick = openCreate;

  // Danh sách tòa trong phạm vi được xem (lấy từ tóm tắt phòng)
  Http.get('/api/rooms/page', { limit: 1 }).then(r => {
    const bs = Object.keys((r.summary && r.summary.byBuilding) || {});
    root.querySelector('#fBuilding').innerHTML = '<option value="">Tất cả tòa</option>' + bs.map(b => `<option value="${UI.esc(b)}">Tòa ${UI.esc(b)}</option>`).join('');
  }).catch(() => { });
  load();
})();
