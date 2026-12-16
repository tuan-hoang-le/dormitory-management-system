(() => {
  const user = Layout.mount('rooms', 'Quản lý phòng');
  if (!user) return;
  const isStaff = user.role !== 'student';
  const canManage = can('rooms.manage');
  const root = document.getElementById('content');
  if (!isStaff) { StudentRooms(root); return; }
  const state = { q: '', status: '', building: '', roomType: '', floor: '', availableOnly: false };

  const canPriceLabel = can('roomTypes.manage') ? '' : 'Mức giảm do quản trị viên cấu hình.';
  root.innerHTML = `
    <div class="card-x">
      <div class="d-flex flex-wrap gap-2 mb-3" id="bTabs"></div>
      <div class="toolbar mb-3">
        <div class="filters">
          <div class="input-group search-box">
            <span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" placeholder="Mã phòng, tên phòng..." autocomplete="off">
          </div>
          <select id="fType" class="form-select" style="width:auto"><option value="">Tất cả loại phòng</option></select>
          <select id="fFloor" class="form-select" style="width:auto"><option value="">Tất cả tầng</option>${[1, 2, 3, 4, 5, 6, 7, 8].map(f => `<option value="${f}">Tầng ${f}</option>`).join('')}</select>
          <select id="fStatus" class="form-select" style="width:auto">${UI.options('room', '', 'Tất cả trạng thái')}</select>
          <div class="form-check ms-1">
            <input class="form-check-input" type="checkbox" id="fAvail">
            <label class="form-check-label" for="fAvail">Chỉ phòng còn chỗ</label>
          </div>
        </div>
        ${canManage ? '<button class="btn btn-primary" id="btnAdd"><i class="bi bi-plus-lg me-1"></i>Thêm phòng</button>' : ''}
      </div>
      <div class="table-responsive il-scroll" id="scroller"><table class="table table-x">
        <thead><tr><th>Mã phòng</th><th>Tòa</th><th>Tên / Loại phòng</th><th>Tầng</th><th>Sức chứa & Đang ở</th><th>Còn trống</th><th>Trạng thái</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="tbody"></tbody></table></div>
      <div class="d-flex flex-wrap justify-content-between align-items-center mt-3 gap-2">
        <div class="text-muted small" id="count"></div>
        <nav><ul class="pagination pagination-sm mb-0" id="pager"></ul></nav>
      </div>
    </div>
    <div class="card-x mt-3">
      <div class="d-flex justify-content-between align-items-center mb-2">
        <div><h6 class="fw-bold mb-0"><i class="bi bi-tags me-1"></i>Bảng giá thuê theo loại phòng</h6>
          <div class="small text-muted">Hợp đồng mới tự lấy giá theo loại phòng sinh viên đang ở. ${can('roomTypes.manage') ? '' : 'Giá do quản trị viên cấu hình.'}</div></div>
        ${can('roomTypes.manage') ? '<button class="btn btn-outline-primary btn-sm" id="btnPrice"><i class="bi bi-plus-lg me-1"></i>Thêm / sửa giá</button>' : ''}
      </div>
      <div class="table-responsive"><table class="table table-x mb-0"><thead><tr><th>Loại phòng</th><th class="text-end">Giá thuê / tháng</th><th>Ghi chú</th><th class="text-center">Số phòng</th><th>Cập nhật</th>${can('roomTypes.manage') ? '<th class="text-end">Thao tác</th>' : ''}</tr></thead>
        <tbody id="priceBody"></tbody></table></div>
    </div>
    <div class="card-x mt-3">
      <h6 class="fw-bold mb-0"><i class="bi bi-star me-1"></i>Mức giảm tiền phòng theo diện ưu tiên</h6>
      <div class="small text-muted mb-2">Chỉ áp dụng cho sinh viên có minh chứng đã được nhân viên xác nhận, khi lập hóa đơn mới. Không giảm tiền điện, nước và phí khác. ${canPriceLabel}</div>
      <div class="table-responsive"><table class="table table-x mb-0"><thead><tr><th>Diện ưu tiên</th><th class="text-end">Giảm tiền phòng</th>${can('roomTypes.manage') ? '<th class="text-end">Thao tác</th>' : ''}</tr></thead>
        <tbody id="discountBody"></tbody></table></div>
    </div>
    <datalist id="roomTypeList"></datalist>`;

  const tbody = root.querySelector('#tbody');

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
    if (!canManage) return html;
    html += b('edit', 'bi-pencil-square', 'Chỉnh sửa');
    html += r.status === 'MAINTENANCE' || r.status === 'INACTIVE'
      ? b('activate', 'bi-check-circle', 'Đưa phòng hoạt động lại', 'text-success')
      : b('maint', 'bi-wrench', 'Chuyển sang bảo trì', 'text-warning');
    html += b('delete', 'bi-trash', 'Xóa phòng', 'text-danger');
    return html;
  };

  const rowHtml = r => `<tr data-row-id="${r.id}" class="il-row-enter">
      <td class="fw-semibold">${UI.esc(r.roomCode)}</td>
      <td>${UI.esc(r.building || '—')}</td>
      <td>${UI.esc(r.roomName || '—')}<div class="small text-muted">${UI.esc(r.roomType || '')}${r.monthlyPrice != null ? ` · <b>${UI.money(r.monthlyPrice)}</b>/tháng` : ''}</div></td>
      <td>${r.floorNumber ?? '—'}</td>
      <td>${occupancyBar(r)}</td>
      <td><span class="${r.freeSlots > 0 ? 'text-success fw-semibold' : 'text-muted'}">${r.freeSlots} chỗ</span></td>
      <td>${UI.badge('room', r.status)}</td>
      <td class="text-end text-nowrap">${actions(r)}</td></tr>`;

  const skeletonRow = () => `<tr data-sk>
      <td><span class="sk" style="width:48px"></span></td><td><span class="sk" style="width:16px"></span></td>
      <td><span class="sk" style="width:70%"></span><br><span class="sk mt-2" style="width:50%;height:9px"></span></td>
      <td><span class="sk" style="width:14px"></span></td><td><span class="sk" style="width:110px"></span></td>
      <td><span class="sk" style="width:46px"></span></td><td><span class="sk sk-pill"></span></td>
      <td class="text-end"><span class="sk" style="width:${canManage ? 120 : 32}px"></span></td></tr>`;

  // Tab theo tòa: số phòng, đang ở / sức chứa, còn trống (trong phạm vi được giao)
  const renderTabs = byBuilding => {
    const all = Object.values(byBuilding).reduce((a, x) => ({ rooms: a.rooms + x.rooms, capacity: a.capacity + x.capacity, occupied: a.occupied + x.occupied, free: a.free + x.free }), { rooms: 0, capacity: 0, occupied: 0, free: 0 });
    const f = n => Number(n).toLocaleString('vi-VN');
    const tab = (b, x, label) => `<button class="btn btn-sm text-start ${state.building === b ? 'btn-primary' : 'btn-outline-primary'}" data-b="${b}">
        <div class="fw-semibold">${label} <span class="small opacity-75">· ${f(x.rooms)} phòng</span></div>
        <div class="small ${state.building === b ? '' : 'text-muted'}">${f(x.occupied)}/${f(x.capacity)} người · còn ${f(x.free)}</div></button>`;
    root.querySelector('#bTabs').innerHTML = tab('', all, 'Tất cả') + Object.entries(byBuilding).map(([b, x]) => tab(b, x, 'Tòa ' + UI.esc(b))).join('');
  };

  const paged = PagedList.create({
    scroller: root.querySelector('#scroller'), body: tbody, pager: root.querySelector('#pager'), count: root.querySelector('#count'),
    cols: 8, size: 100, rowHeight: 62, unit: 'phòng', emptyText: 'Không có phòng phù hợp',
    row: rowHtml, skeleton: skeletonRow,
    fetch: (offset, limit) => Http.get('/api/rooms/page', {
      q: state.q, building: state.building, roomType: state.roomType, floor: state.floor,
      status: state.availableOnly ? '' : state.status, availableOnly: state.availableOnly, offset, limit
    }),
    onSummary: s => renderTabs(s.byBuilding || {})
  });
  const load = () => paged.reload();
  const refreshRow = async id => {
    try { paged.replace(id, (await Http.get(`/api/rooms/${id}`)).room); } catch (e) { paged.reload(true); }
  };
  const find = id => paged.find(id);

  const roomForm = (r = {}) => `<div class="row g-3">
    ${UI.field('Mã phòng', `<input name="roomCode" class="form-control" maxlength="20" value="${UI.esc(r.roomCode || '')}" required>`, 6)}
    ${UI.field('Tòa', `<input name="building" class="form-control text-uppercase" maxlength="20" value="${UI.esc(r.building || '')}" placeholder="Tự lấy theo mã">`, 6, user.buildings ? `Bạn phụ trách: ${UI.esc(user.buildings.join(', '))}` : 'Để trống = chữ cái đầu mã phòng')}
    ${UI.field('Tên phòng', `<input name="roomName" class="form-control" maxlength="100" value="${UI.esc(r.roomName || '')}">`, 12)}
    ${UI.field('Loại phòng', `<input name="roomType" class="form-control" maxlength="50" list="roomTypeList" value="${UI.esc(r.roomType || '')}" placeholder="VD: Tiêu chuẩn 4 người">`, 12, 'Chọn loại đã có giá để hợp đồng tự lấy giá thuê')}
    ${UI.field('Tầng', `<input name="floorNumber" type="number" min="0" class="form-control" value="${r.floorNumber ?? ''}">`, 6)}
    ${UI.field('Sức chứa', `<input name="capacity" type="number" min="1" max="50" class="form-control" value="${r.capacity ?? 4}" required>`, 6)}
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
      refreshRow(r.id);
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
      refreshRow(r.id);
    } catch (e) { UI.toast(e.message, 'error'); }
  };

  const confirmDelete = r => UI.modal({
    title: `Xóa phòng ${r.roomCode}`, submitText: 'Xác nhận', submitClass: 'btn-danger',
    body: `<p class="mb-0">Xóa phòng <b>${UI.esc(r.roomCode)}</b>? Nếu phòng đã có lịch sử phân phòng hoặc sự cố, hệ thống sẽ chuyển sang trạng thái ngừng sử dụng (INACTIVE).</p>`,
    onSubmit: async () => {
      const res = await Http.del(`/api/rooms/${r.id}`);
      UI.toast(res.message);
      paged.reload(true);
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

  root.querySelector('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); load(); }, 350);
  root.querySelector('#fStatus').onchange = e => { state.status = e.target.value; load(); };
  root.querySelector('#fType').onchange = e => { state.roomType = e.target.value; load(); };
  root.querySelector('#fFloor').onchange = e => { state.floor = e.target.value; load(); };
  root.querySelector('#fAvail').onchange = e => { state.availableOnly = e.target.checked; load(); };
  root.querySelector('#bTabs').onclick = e => { const b = e.target.closest('[data-b]'); if (b) { state.building = b.dataset.b; load(); } };
  const btnAdd = root.querySelector('#btnAdd');
  if (btnAdd) btnAdd.onclick = openCreate;

  // Bảng giá theo loại phòng
  const priceBody = root.querySelector('#priceBody');
  const canPrice = can('roomTypes.manage');
  let prices = [];
  const loadPrices = async () => {
    try {
      prices = await Http.get('/api/room-types');
      priceBody.innerHTML = prices.map(p => `<tr>
        <td class="fw-semibold">${UI.esc(p.roomType)}</td>
        <td class="text-end">${p.monthlyPrice != null ? UI.money(p.monthlyPrice) : '<span class="text-danger small">Chưa có giá</span>'}</td>
        <td class="small">${UI.esc(p.description || '')}</td>
        <td class="text-center">${p.rooms}</td>
        <td class="small text-muted">${p.updatedAt ? UI.datetime(p.updatedAt) : '—'}</td>
        ${canPrice ? `<td class="text-end text-nowrap"><button class="btn btn-sm btn-light" data-price="edit" data-type="${UI.esc(p.roomType)}"><i class="bi bi-pencil-square text-primary"></i></button>
          ${p.monthlyPrice != null ? `<button class="btn btn-sm btn-light" data-price="del" data-type="${UI.esc(p.roomType)}"><i class="bi bi-trash text-danger"></i></button>` : ''}</td>` : ''}</tr>`).join('') || UI.empty(canPrice ? 6 : 5, 'Chưa có loại phòng');
      root.querySelector('#roomTypeList').innerHTML = prices.map(p => `<option value="${UI.esc(p.roomType)}">`).join('');
      root.querySelector('#fType').innerHTML = '<option value="">Tất cả loại phòng</option>' + prices.map(p => `<option value="${UI.esc(p.roomType)}" ${state.roomType === p.roomType ? 'selected' : ''}>${UI.esc(p.roomType)}</option>`).join('');
    } catch (e) { priceBody.innerHTML = UI.errorRow(canPrice ? 6 : 5, e.message); }
  };
  const openPrice = (p = {}) => UI.modal({
    title: p.roomType ? `Giá thuê: ${p.roomType}` : 'Thêm giá theo loại phòng', submitText: 'Lưu giá',
    body: `<div class="row g-3">
      ${UI.field('Loại phòng', `<input name="roomType" class="form-control" maxlength="50" value="${UI.esc(p.roomType || '')}" ${p.roomType ? 'readonly' : ''} required>`, 6)}
      ${UI.field('Giá thuê / tháng (VNĐ)', `<input name="monthlyPrice" type="number" min="0" step="1000" class="form-control" value="${p.monthlyPrice ?? ''}" required>`, 6)}
      ${UI.field('Ghi chú', `<input name="description" class="form-control" maxlength="255" value="${UI.esc(p.description || '')}">`, 12)}
      <div class="col-12 small text-muted">Giá mới áp dụng cho hợp đồng lập sau thời điểm này; hợp đồng đã lập giữ nguyên giá.</div>
    </div>`,
    onSubmit: async d => {
      await Http.put('/api/room-types', { roomType: d.roomType.trim(), monthlyPrice: Number(d.monthlyPrice), description: d.description || null });
      UI.toast('Đã lưu giá thuê');
      loadPrices(); paged.reload(true);
    }
  });
  priceBody.addEventListener('click', async e => {
    const b = e.target.closest('[data-price]');
    if (!b) return;
    const p = prices.find(x => x.roomType === b.dataset.type);
    if (b.dataset.price === 'edit') openPrice(p);
    else {
      try { await Http.del(`/api/room-types?roomType=${encodeURIComponent(p.roomType)}`); UI.toast('Đã xóa giá'); loadPrices(); paged.reload(true); }
      catch (ex) { UI.toast(ex.message, 'error'); }
    }
  });
  if (canPrice) root.querySelector('#btnPrice').onclick = () => openPrice();
  loadPrices();

  const discountBody = root.querySelector('#discountBody');
  const discountCols = canPrice ? 3 : 2;
  let discounts = [];
  const loadDiscounts = async () => {
    try {
      discounts = await Http.get('/api/priority-discounts');
      discountBody.innerHTML = discounts.map(d => `<tr><td>${d.rank}. ${UI.esc(d.label)}</td>
        <td class="text-end fw-semibold">${d.percent ? `${d.percent}%` : '<span class="text-muted fw-normal">Không giảm</span>'}</td>
        ${canPrice ? `<td class="text-end"><button class="btn btn-sm btn-light" data-discount="${d.priorityGroup}" title="Sửa mức giảm"><i class="bi bi-pencil-square text-primary"></i></button></td>` : ''}</tr>`).join('');
    } catch (e) { discountBody.innerHTML = UI.errorRow(discountCols, e.message); }
  };
  discountBody.addEventListener('click', e => {
    const b = e.target.closest('[data-discount]');
    if (!b) return;
    const d = discounts.find(x => x.priorityGroup === b.dataset.discount);
    UI.modal({
      title: 'Mức giảm tiền phòng', submitText: 'Lưu mức giảm',
      body: `<p>${UI.esc(d.label)}</p><div class="row g-3">${UI.field('Giảm (%)', `<input name="percent" type="number" min="0" max="100" step="1" class="form-control" value="${d.percent}" required>`, 6,
        'Nhập 0 nếu không giảm. Áp dụng cho hóa đơn lập từ bây giờ; hóa đơn đã lập giữ nguyên.')}</div>`,
      onSubmit: async f => {
        await Http.put(`/api/priority-discounts/${d.priorityGroup}`, { percent: Number(f.percent) });
        UI.toast('Đã lưu mức giảm');
        loadDiscounts();
      }
    });
  });
  loadDiscounts();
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
              <div class="text-muted">${UI.esc(r.roomName || '')}${r.building ? ' · Tòa ' + UI.esc(r.building) : ''}</div></div>
          </div>
          ${UI.badge('room', r.status)}
        </div>
        <div class="row g-3 mb-3">
          ${info('Loại phòng', UI.esc(r.roomType || '—'))}
          ${info('Tầng', r.floorNumber ?? '—')}
          ${info('Ở từ ngày', UI.date(res.since))}
          ${info('Còn trống', `${r.freeSlots} chỗ`)}
          ${info('Giá thuê', r.monthlyPrice != null ? UI.money(r.monthlyPrice) + '/tháng' : '—')}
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
    const state = { q: '', building: '', roomType: '' };
    root.innerHTML = `
      ${pending ? `<div class="alert alert-info d-flex justify-content-between align-items-center flex-wrap gap-2">
        <span><i class="bi bi-hourglass-split me-2"></i>Bạn đã gửi đăng ký${pending.preferredRoomCode ? ` phòng <b>${UI.esc(pending.preferredRoomCode)}</b>` : ''}, đang chờ nhân viên duyệt.</span>
        <a href="registrations.html" class="fw-semibold text-decoration-none">Xem / hủy đăng ký <i class="bi bi-arrow-right"></i></a></div>`
        : '<div class="alert alert-light border"><i class="bi bi-info-circle me-2"></i>Bạn chưa có phòng. Chọn một phòng còn chỗ bên dưới và bấm <b>Đăng ký</b>; nhân viên phụ trách tòa sẽ duyệt và bạn nhận được thông báo.</div>'}
      <div class="card-x">
        <div class="d-flex flex-wrap gap-2 mb-3" id="bTabs"></div>
        <div class="d-flex flex-wrap gap-2 mb-3">
          <div class="input-group search-box"><span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" placeholder="Tìm mã phòng, tên phòng..." autocomplete="off"></div>
          <select id="fType" class="form-select" style="width:auto"><option value="">Tất cả loại phòng</option></select>
        </div>
        <div class="il-scroll px-1" id="scroller"><div class="row g-3" id="roomGrid"></div></div>
        <div class="d-flex flex-wrap justify-content-between align-items-center mt-3 gap-2">
          <div class="text-muted small" id="count"></div>
          <nav><ul class="pagination pagination-sm mb-0" id="pager"></ul></nav>
        </div>
      </div>`;
    const grid = root.querySelector('#roomGrid');
    const card = r => `
        <div class="col-md-6 col-xl-4 il-row-enter" data-row-id="${r.id}"><div class="border rounded-3 p-3 h-100 d-flex flex-column">
          <div class="d-flex justify-content-between"><div><div class="fs-5 fw-bold">${UI.esc(r.roomCode)}</div>
            <div class="small text-muted">${r.building ? 'Tòa ' + UI.esc(r.building) + ' · ' : ''}Tầng ${r.floorNumber ?? '—'}</div></div>
            <span class="text-success fw-semibold">${r.freeSlots} chỗ trống</span></div>
          <div class="small my-2">${UI.esc(r.roomType || '')}${r.description ? `<div class="text-muted">${UI.esc(r.description)}</div>` : ''}</div>
          <div class="small text-muted mb-2">Đang ở ${r.occupied}/${r.capacity} người${r.monthlyPrice != null ? ` · <b class="text-dark">${UI.money(r.monthlyPrice)}</b>/tháng` : ''}</div>
          <button class="btn btn-primary btn-sm mt-auto" data-reg="${r.id}" ${pending ? 'disabled' : ''}><i class="bi bi-send me-1"></i>Đăng ký phòng này</button>
        </div></div>`;
    const skeletonCard = () => `<div class="col-md-6 col-xl-4" data-sk><div class="border rounded-3 p-3 h-100">
        <div class="d-flex justify-content-between mb-2"><span class="sk" style="width:70px;height:20px"></span><span class="sk" style="width:80px"></span></div>
        <span class="sk mb-3" style="width:45%"></span><span class="sk mb-2" style="width:85%"></span><span class="sk mb-3" style="width:60%"></span>
        <span class="sk" style="height:30px;border-radius:8px"></span></div></div>`;
    const renderTabs = byBuilding => {
      const tab = (b, label, free) => `<button class="btn btn-sm ${state.building === b ? 'btn-primary' : 'btn-outline-primary'}" data-b="${b}">${label}${free != null ? ` <span class="badge ${state.building === b ? 'text-bg-light' : 'text-bg-primary'} ms-1">còn ${free.toLocaleString('vi-VN')} chỗ</span>` : ''}</button>`;
      root.querySelector('#bTabs').innerHTML = tab('', 'Tất cả tòa') + Object.entries(byBuilding).map(([b, x]) => tab(b, 'Tòa ' + UI.esc(b), x.free)).join('');
    };
    const paged = PagedList.create({
      scroller: root.querySelector('#scroller'), body: grid, pager: root.querySelector('#pager'), count: root.querySelector('#count'),
      cols: 1, size: 100, rowHeight: 210, perRow: window.innerWidth >= 1200 ? 3 : window.innerWidth >= 768 ? 2 : 1,
      unit: 'phòng còn chỗ', emptyText: 'Không có phòng còn chỗ phù hợp', row: card, skeleton: skeletonCard,
      fetch: (offset, limit) => Http.get('/api/rooms/page', { q: state.q, building: state.building, roomType: state.roomType, availableOnly: true, offset, limit }),
      onSummary: s => renderTabs(s.byBuilding || {})
    });
    grid.onclick = e => {
      const b = e.target.closest('[data-reg]');
      if (!b) return;
      const r = paged.find(b.dataset.reg);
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
    root.querySelector('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); paged.reload(); }, 350);
    root.querySelector('#fType').onchange = e => { state.roomType = e.target.value; paged.reload(); };
    root.querySelector('#bTabs').onclick = e => { const b = e.target.closest('[data-b]'); if (b) { state.building = b.dataset.b; paged.reload(); } };
    Http.get('/api/room-types').then(ps => {
      root.querySelector('#fType').innerHTML = '<option value="">Tất cả loại phòng</option>' + ps.map(p => `<option value="${UI.esc(p.roomType)}">${UI.esc(p.roomType)}${p.monthlyPrice != null ? ' – ' + UI.money(p.monthlyPrice) : ''}</option>`).join('');
    }).catch(() => { });
    paged.reload();
  };

  root.innerHTML = '<div class="text-center text-muted py-5"><span class="spinner-border spinner-border-sm me-2"></span>Đang tải...</div>';
  Http.get('/api/lookups/my-residence')
    .then(res => res.roomId ? showMyRoom(res) : showRoomList())
    .catch(e => { root.innerHTML = `<div class="alert alert-danger">${UI.esc(e.message)}</div>`; });
}
