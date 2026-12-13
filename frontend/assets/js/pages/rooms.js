(() => {
  const user = Layout.mount('rooms', 'Quản lý phòng');
  if (!user) return;
  const isStaff = can('rooms.manage');
  const root = document.getElementById('content');
  if (!isStaff) { StudentRooms(root); return; }
  const state = { q: '', status: '', availableOnly: false, rows: [] };

  root.innerHTML = `
    <div class="card-x">
      <div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
        <div class="d-flex flex-wrap gap-2 align-items-center">
          <div class="input-group" style="max-width:260px">
            <span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" aria-label="Tìm kiếm phòng" placeholder="Mã phòng, tên phòng...">
          </div>
          <select id="fStatus" class="form-select" aria-label="Lọc trạng thái phòng" style="width:auto">${UI.options('room', '', 'Tất cả trạng thái')}</select>
          <div class="form-check ms-1">
            <input class="form-check-input" type="checkbox" id="fAvail">
            <label class="form-check-label" for="fAvail">Chỉ phòng còn chỗ</label>
          </div>
        </div>
        ${isStaff ? '<button class="btn btn-primary" id="btnAdd"><i class="bi bi-plus-lg me-1"></i>Thêm phòng</button>' : ''}
      </div>
      <div class="table-responsive"><table class="table table-x">
        <thead><tr><th>Mã phòng</th><th>Tòa</th><th>Tên / Loại phòng</th><th>Tầng</th><th>Sức chứa & Đang ở</th><th>Còn trống</th><th>Trạng thái</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="tbody">${UI.loading(8)}</tbody></table></div>
      <div class="text-muted small mt-2" id="count"></div>
    </div>`;

  const tbody = root.querySelector('#tbody');
  const find = id => state.rows.find(r => r.id == id);

  const occupancyBar = r => {
    const pct = r.capacity ? Math.min(100, Math.round((r.occupied / r.capacity) * 100)) : 0;
    const cls = pct >= 100 ? 'bg-danger' : pct > 0 ? 'bg-primary' : 'bg-secondary';
    return `<div style="min-width:120px"><small class="fw-semibold">${r.occupied}/${r.capacity} người</small>
      <div class="progress mt-1" style="height:6px"><div class="progress-bar ${cls}" style="width:${pct}%"></div></div></div>`;
  };

  const actions = r => {
    const b = (act, icon, title, cls = 'text-primary') =>
      `<button class="btn btn-sm btn-light" data-act="${act}" data-id="${r.id}" title="${title}"><i class="bi ${icon} ${cls}"></i></button>`;
    let html = b('view', 'bi-eye', 'Chi tiết phòng');
    if (!isStaff) return html;
    html += b('edit', 'bi-pencil-square', 'Chỉnh sửa');
    html += r.status === 'MAINTENANCE' || r.status === 'INACTIVE'
      ? b('activate', 'bi-check-circle', 'Đưa phòng hoạt động lại', 'text-success')
      : (r.occupied > 0
        ? `<button class="btn btn-sm btn-light" disabled title="Phòng đang có người ở, không thể chuyển sang bảo trì"><i class="bi bi-wrench text-muted"></i></button>`
        : b('maint', 'bi-wrench', 'Chuyển sang bảo trì', 'text-warning'));
    html += b('delete', 'bi-trash', 'Xóa phòng', 'text-danger');
    return html;
  };

  const render = () => {
    tbody.innerHTML = state.rows.map(r => `<tr>
      <td class="fw-semibold">${UI.esc(r.roomCode)}</td>
      <td>${UI.esc(r.building || '—')}</td>
      <td>${UI.esc(r.roomName || '—')}<div class="small text-muted">${UI.esc(r.roomType || '')}</div></td>
      <td>${r.floorNumber ?? '—'}</td>
      <td>${occupancyBar(r)}</td>
      <td><span class="${r.freeSlots > 0 ? 'text-success fw-semibold' : 'text-muted'}">${r.freeSlots} chỗ</span></td>
      <td>${UI.badge('room', r.status)}</td>
      <td class="text-end text-nowrap">${actions(r)}</td></tr>`).join('') || UI.empty(8);
    root.querySelector('#count').textContent = `${state.rows.length} phòng`;
  };

  const load = async () => {
    tbody.innerHTML = UI.loading(8);
    try {
      const url = state.availableOnly ? '/api/rooms/available' : '/api/rooms';
      state.rows = await Http.get(url, { q: state.q, status: state.availableOnly ? '' : state.status });
      render();
    } catch (e) {
      tbody.innerHTML = UI.errorRow(8, e.message);
    }
  };

  const roomForm = (r = {}) => `<div class="row g-3">
    ${UI.field('Mã phòng', `<input name="roomCode" class="form-control" maxlength="20" value="${UI.esc(r.roomCode || '')}" required>`, 4)}
    ${UI.field('Tòa', `<input name="building" class="form-control text-uppercase" maxlength="20" value="${UI.esc(r.building || '')}" placeholder="Tự lấy theo mã">`, 2, user.buildings ? `Bạn phụ trách: ${UI.esc(user.buildings.join(', '))}` : 'Để trống = chữ cái đầu mã phòng')}
    ${UI.field('Tên phòng', `<input name="roomName" class="form-control" maxlength="100" value="${UI.esc(r.roomName || '')}">`, 6)}
    ${UI.field('Loại phòng', `<input name="roomType" class="form-control" maxlength="50" value="${UI.esc(r.roomType || '')}" placeholder="VD: Tiêu chuẩn 4 người">`, 6)}
    ${UI.field('Tầng', `<input name="floorNumber" type="number" min="0" class="form-control" value="${r.floorNumber ?? ''}">`, 3)}
    ${UI.field('Sức chứa', `<input name="capacity" type="number" min="1" max="50" class="form-control" value="${r.capacity ?? 4}" required>`, 3)}
    ${UI.field('Mô tả', `<textarea name="description" class="form-control" rows="2" maxlength="1000">${UI.esc(r.description || '')}</textarea>`, 12)}
  </div>`;

  const openCreate = () => UI.modal({
    title: 'Thêm phòng mới', submitText: 'Thêm phòng',
    body: roomForm(),
    onSubmit: async d => {
      await Http.post('/api/rooms', {
        roomCode: d.roomCode.trim(), building: d.building ? d.building.trim().toUpperCase() : null, roomName: d.roomName || null, roomType: d.roomType || null,
        floorNumber: d.floorNumber !== '' ? Number(d.floorNumber) : null,
        capacity: Number(d.capacity), description: d.description || null
      });
      UI.toast('Đã thêm phòng mới (trạng thái Trống)');
      load();
    }
  });

  const openEdit = r => UI.modal({
    title: `Cập nhật phòng ${r.roomCode}`,
    body: roomForm(r),
    onSubmit: async d => {
      await Http.put(`/api/rooms/${r.id}`, {
        roomCode: d.roomCode.trim(), building: d.building ? d.building.trim().toUpperCase() : null, roomName: d.roomName || null, roomType: d.roomType || null,
        floorNumber: d.floorNumber !== '' ? Number(d.floorNumber) : null,
        capacity: Number(d.capacity), description: d.description || null
      });
      UI.toast('Đã cập nhật thông tin phòng');
      load();
    }
  });

  const openDetail = async r => {
    const m = UI.modal({ title: `Chi tiết phòng ${r.roomCode}`, size: 'modal-lg', body: '<div class="text-center py-4"><span class="spinner-border"></span></div>' });
    try {
      const d = await Http.get(`/api/rooms/${r.id}`);
      const x = d.room;
      m.setBody(`
        <div class="row g-3 mb-3">
          <div class="col-md-4"><div class="small text-muted">Mã phòng</div><div class="fw-semibold">${UI.esc(x.roomCode)} · Tòa ${UI.esc(x.building || '—')}</div></div>
          <div class="col-md-4"><div class="small text-muted">Loại phòng</div>${UI.esc(x.roomType || '—')}</div>
          <div class="col-md-4"><div class="small text-muted">Trạng thái</div>${UI.badge('room', x.status)}</div>
          <div class="col-md-4"><div class="small text-muted">Sức chứa</div>${x.capacity} người</div>
          <div class="col-md-4"><div class="small text-muted">Đang ở</div>${x.occupied} người</div>
          <div class="col-md-4"><div class="small text-muted">Còn trống</div><b>${x.freeSlots} chỗ</b></div>
          <div class="col-12"><div class="small text-muted">Mô tả</div>${UI.esc(x.description || '—')}</div>
        </div>
        ${isStaff ? `<h6 class="fw-bold">Sinh viên đang cư trú (${d.residents.length})</h6>
          <div class="table-responsive"><table class="table table-x table-sm">
            <thead><tr><th>Mã SV</th><th>Họ tên</th><th>Lớp</th><th>SĐT</th><th>Ngày vào ở</th></tr></thead>
            <tbody>${d.residents.map(s => `<tr><td>${UI.esc(s.studentCode)}</td><td>${UI.esc(s.fullName)}</td><td>${UI.esc(s.className || '—')}</td><td>${UI.esc(s.phoneNumber || '—')}</td><td>${UI.date(s.startDate)}</td></tr>`).join('') || UI.empty(5, 'Phòng hiện chưa có sinh viên')}</tbody>
          </table></div>` : ''}`);
    } catch (e) { m.error(e.message); }
  };

  const changeStatus = async (r, status) => {
    try {
      await Http.post(`/api/rooms/${r.id}/status`, { status });
      UI.toast(`Đã cập nhật trạng thái phòng ${r.roomCode}`);
      load();
    } catch (e) { UI.toast(e.message, 'error'); }
  };

  const confirmDelete = r => UI.modal({
    title: `Xóa phòng ${r.roomCode}`, submitText: 'Xác nhận', submitClass: 'btn-danger',
    body: `<p class="mb-0">Xóa phòng <b>${UI.esc(r.roomCode)}</b>? Nếu phòng đã có lịch sử phân phòng hoặc sự cố, hệ thống sẽ chuyển sang trạng thái ngừng sử dụng (INACTIVE).</p>`,
    onSubmit: async () => {
      const res = await Http.del(`/api/rooms/${r.id}`);
      UI.toast(res.message);
      load();
    }
  });

  tbody.addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (!b) return;
    const r = find(b.dataset.id);
    if (b.dataset.act === 'view') openDetail(r);
    else if (b.dataset.act === 'edit') openEdit(r);
    else if (b.dataset.act === 'maint') changeStatus(r, 'MAINTENANCE');
    else if (b.dataset.act === 'activate') changeStatus(r, 'EMPTY');
    else if (b.dataset.act === 'delete') confirmDelete(r);
  });

  root.querySelector('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); load(); });
  root.querySelector('#fStatus').onchange = e => { state.status = e.target.value; load(); };
  root.querySelector('#fAvail').onchange = e => { state.availableOnly = e.target.checked; load(); };
  const btnAdd = root.querySelector('#btnAdd');
  if (btnAdd) btnAdd.onclick = openCreate;
  load();
})();

/**
 * Sinh viên: đang ở thì chỉ thấy thông tin phòng của mình (không tìm kiếm);
 * chưa có phòng thì thấy danh sách phòng còn chỗ, có tìm kiếm, để đăng ký ngay.
 */
function StudentRooms(root) {
  const info = (label, value, col = 3) => `<div class="col-6 col-md-${col}"><div class="small text-muted">${label}</div><div class="fw-semibold">${value}</div></div>`;

  const showMyRoom = async res => {
    Layout.setTitle('Phòng của tôi');
    const { room: r } = await Http.get(`/api/rooms/${res.roomId}`);
    const pct = r.capacity ? Math.min(100, Math.round(r.occupied / r.capacity * 100)) : 0;
    root.innerHTML = `
      <div class="card-x">
        <div class="d-flex flex-wrap justify-content-between align-items-start gap-3 mb-3">
          <div class="d-flex align-items-center gap-3">
            <div class="stat-icon g1" style="width:56px;height:56px;border-radius:14px;display:grid;place-items:center;font-size:1.5rem;color:#fff"><i class="bi bi-door-open-fill"></i></div>
            <div><div class="small text-muted">Bạn đang ở</div><div class="fs-3 fw-bold">Phòng ${UI.esc(r.roomCode)}</div>
              <div class="text-muted">${[r.roomType, r.building ? 'Tòa ' + r.building : ''].filter(Boolean).map(UI.esc).join(' · ')}</div></div>
          </div>
          ${UI.badge('room', r.status)}
        </div>
        <div class="row g-3 mb-3">
          ${info('Loại phòng', UI.esc(r.roomType || '—'))}
          ${info('Tầng', r.floorNumber ?? '—')}
          ${info('Ở từ ngày', UI.date(res.since))}
          ${info('Còn trống', `${r.freeSlots} chỗ`)}
          <div class="col-12"><div class="small text-muted mb-1">Số người đang ở: <b>${r.occupied}/${r.capacity}</b></div>
            <div class="progress" style="height:8px"><div class="progress-bar" style="width:${pct}%"></div></div></div>
          ${r.description ? `<div class="col-12"><div class="small text-muted">Mô tả</div>${UI.esc(r.description)}</div>` : ''}
        </div>
        <div class="d-flex flex-wrap gap-2">
          <a class="btn btn-outline-primary" href="contracts.html"><i class="bi bi-file-earmark-text me-1"></i>Hợp đồng của tôi</a>
          <a class="btn btn-outline-primary" href="payments.html"><i class="bi bi-receipt me-1"></i>Hóa đơn</a>
          <a class="btn btn-outline-danger" href="requests.html"><i class="bi bi-tools me-1"></i>Báo sự cố phòng này</a>
        </div>
      </div>`;
  };

  const showRoomList = async () => {
    Layout.setTitle('Đăng ký phòng');
    const regs = await Http.get('/api/registrations', { status: 'PENDING' });
    const pending = regs[0] || null;
    const state = { q: '', rows: [] };
    root.innerHTML = `
      ${pending ? `<div class="alert alert-info d-flex justify-content-between align-items-center flex-wrap gap-2">
        <span><i class="bi bi-hourglass-split me-2"></i>Bạn đã gửi đăng ký${pending.preferredRoomCode ? ` phòng <b>${UI.esc(pending.preferredRoomCode)}</b>` : ''}, đang chờ nhân viên duyệt.</span>
        <a href="registrations.html" class="fw-semibold text-decoration-none">Xem / hủy đăng ký <i class="bi bi-arrow-right"></i></a></div>`
        : '<div class="alert alert-light border"><i class="bi bi-info-circle me-2"></i>Bạn chưa có phòng. Chọn một phòng còn chỗ bên dưới và bấm <b>Đăng ký</b>; nhân viên phụ trách tòa sẽ duyệt và bạn nhận được thông báo.</div>'}
      <div class="card-x">
        <div class="d-flex flex-wrap gap-2 mb-3">
          <div class="input-group" style="max-width:300px"><span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" placeholder="Tìm mã phòng, tên phòng..."></div>
        </div>
        <div class="row g-3" id="roomGrid"></div>
        <div class="text-muted small mt-2" id="count"></div>
      </div>`;
    const grid = root.querySelector('#roomGrid');
    const render = () => {
      grid.innerHTML = state.rows.map(r => `
        <div class="col-md-6 col-xl-4"><div class="border rounded-3 p-3 h-100 d-flex flex-column">
          <div class="d-flex justify-content-between"><div><div class="fs-5 fw-bold">${UI.esc(r.roomCode)}</div>
            <div class="small text-muted">${r.building ? 'Tòa ' + UI.esc(r.building) + ' · ' : ''}Tầng ${r.floorNumber ?? '—'}</div></div>
            <span class="text-success fw-semibold">${r.freeSlots} chỗ trống</span></div>
          <div class="small my-2">${UI.esc(r.roomType || '')}${r.description ? `<div class="text-muted">${UI.esc(r.description)}</div>` : ''}</div>
          <div class="small text-muted mb-2">Đang ở ${r.occupied}/${r.capacity} người</div>
          <button class="btn btn-primary btn-sm mt-auto" data-reg="${r.id}" ${pending ? 'disabled' : ''}><i class="bi bi-send me-1"></i>Đăng ký phòng này</button>
        </div></div>`).join('') || '<div class="col-12 text-center text-muted py-4">Không có phòng còn chỗ phù hợp</div>';
      root.querySelector('#count').textContent = `${state.rows.length} phòng còn chỗ`;
    };
    const load = async () => {
      grid.innerHTML = '<div class="col-12 text-center py-4"><span class="spinner-border spinner-border-sm"></span></div>';
      try { state.rows = await Http.get('/api/rooms/available', { q: state.q }); render(); }
      catch (e) { grid.innerHTML = `<div class="col-12 alert alert-danger">${UI.esc(e.message)}</div>`; }
    };
    grid.onclick = e => {
      const b = e.target.closest('[data-reg]');
      if (!b) return;
      const r = state.rows.find(x => x.id == b.dataset.reg);
      UI.modal({
        title: `Đăng ký phòng ${r.roomCode}`, submitText: 'Gửi đăng ký',
        body: `<p class="mb-0">Gửi yêu cầu đăng ký ở phòng <b>${UI.esc(r.roomCode)}</b>${r.building ? ` (tòa ${UI.esc(r.building)})` : ''}? Nhân viên sẽ duyệt và xếp phòng cho bạn.</p>`,
        onSubmit: async () => {
          await Http.post('/api/registrations', { preferredRoomId: r.id });
          UI.toast('Đã gửi đăng ký, vui lòng chờ duyệt');
          showRoomList();
        }
      });
    };
    root.querySelector('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); load(); });
    load();
  };

  root.innerHTML = '<div class="text-center text-muted py-5"><span class="spinner-border spinner-border-sm me-2"></span>Đang tải...</div>';
  Http.get('/api/lookups/my-residence')
    .then(res => res.roomId ? showMyRoom(res) : showRoomList())
    .catch(e => { root.innerHTML = `<div class="alert alert-danger">${UI.esc(e.message)}</div>`; });
}
