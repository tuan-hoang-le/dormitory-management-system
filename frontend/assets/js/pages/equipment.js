(() => {
  const user = Layout.mount('equipment', 'Quản lý thiết bị');
  if (!user) return;
  const root = document.getElementById('content');
  const isStudent = user.role === 'student';
  const canManage = can('equipment.manage');
  const state = { q: '', roomId: '', status: '', rooms: [] };

  root.innerHTML = `
    ${isStudent ? '<div class="alert alert-light border small"><i class="bi bi-info-circle me-1"></i>Thiết bị đã bàn giao cho phòng bạn. Các thành viên trong phòng có trách nhiệm bảo quản; thấy hư hỏng hãy bấm <b>Báo hỏng</b> để ban quản lý xử lý kịp thời.</div>' : ''}
    <div class="row g-3 mb-3" id="summary"></div>
    <div class="card-x">
      ${isStudent ? '' : `<div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
        <div class="d-flex flex-wrap gap-2">
          <div class="input-group" style="max-width:260px"><span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" placeholder="Mã, tên thiết bị, phòng..."></div>
          <select id="fRoom" class="form-select" style="width:auto"><option value="">Tất cả phòng</option></select>
        </div>
        ${canManage ? '<button class="btn btn-primary" id="btnAdd"><i class="bi bi-plus-lg me-1"></i>Thêm thiết bị</button>' : ''}
      </div>`}
      ${isStudent ? '' : '<div class="d-flex flex-wrap gap-2 mb-3" id="sTabs"></div>'}
      <div class="table-responsive il-scroll" id="scroller"><table class="table table-x align-middle">
        <thead><tr><th>Mã</th><th>Tên thiết bị</th>${isStudent ? '' : '<th>Phòng</th>'}<th class="text-end">Số lượng</th><th class="text-end">Đơn giá</th><th class="text-end">Giá trị</th><th>Tình trạng</th><th>Ghi chú</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="tbody"></tbody></table></div>
      <div class="d-flex flex-wrap justify-content-between align-items-center mt-3 gap-2">
        <div class="text-muted small" id="count"></div>
        <nav><ul class="pagination pagination-sm mb-0" id="pager"></ul></nav>
      </div>
    </div>`;

  const tbody = root.querySelector('#tbody');
  const cols = isStudent ? 8 : 9;

  const rowHtml = e => {
    let acts = '';
    if (isStudent && e.status === 'GOOD') acts = `<button class="btn btn-sm btn-outline-danger" data-act="report" data-id="${e.id}"><i class="bi bi-exclamation-triangle me-1"></i>Báo hỏng</button>`;
    if (canManage) acts = `<button class="btn btn-sm btn-light" data-act="status" data-id="${e.id}" title="Đổi tình trạng"><i class="bi bi-arrow-repeat text-success"></i></button>
      <button class="btn btn-sm btn-light" data-act="edit" data-id="${e.id}" title="Sửa / phân bổ"><i class="bi bi-pencil-square text-primary"></i></button>
      <button class="btn btn-sm btn-light" data-act="delete" data-id="${e.id}" title="Xóa"><i class="bi bi-trash text-danger"></i></button>`;
    return `<tr data-row-id="${e.id}" class="il-row-enter ${e.status === 'LIQUIDATED' ? 'opacity-50' : ''}">
      <td class="fw-semibold text-nowrap">${UI.esc(e.equipmentCode)}</td>
      <td>${UI.esc(e.name)}</td>
      ${isStudent ? '' : `<td>${e.roomCode ? UI.esc(e.roomCode) + `<div class="small text-muted">Tòa ${UI.esc(e.building)}</div>` : '<span class="badge-s b-gray">Trong kho</span>'}</td>`}
      <td class="text-end">${e.quantity}</td>
      <td class="text-end">${UI.money(e.unitValue)}</td>
      <td class="text-end fw-semibold">${UI.money(e.totalValue)}</td>
      <td>${UI.badge('equipment', e.status)}</td>
      <td class="small">${UI.esc(e.note || '')}</td>
      <td class="text-end text-nowrap">${acts}</td></tr>`;
  };

  const renderSummary = sum => {
    const by = sum.byStatus || {};
    root.querySelector('#summary').innerHTML = `
      <div class="col-md-4">${UI.stat('bi-lamp-fill', 'g1', Number(sum.quantity || 0).toLocaleString('vi-VN'), isStudent ? 'Thiết bị trong phòng' : 'Thiết bị đang dùng')}</div>
      <div class="col-md-4">${UI.stat('bi-cash-stack', 'g2', UI.money(sum.totalValue || 0), 'Tổng giá trị', 'fs-5')}</div>
      <div class="col-md-4">${UI.stat('bi-wrench-adjustable', 'g4', ((by.BROKEN || 0) + (by.REPAIRING || 0)).toLocaleString('vi-VN'), 'Hỏng / đang sửa')}</div>`;
    const tabs = root.querySelector('#sTabs');
    if (tabs) tabs.innerHTML = UI.statusTabs('equipment', state.status, by, sum.all);
  };

  const paged = PagedList.create({
    scroller: root.querySelector('#scroller'), body: tbody, pager: root.querySelector('#pager'), count: root.querySelector('#count'),
    cols, size: 100, rowHeight: 58, unit: 'mục thiết bị',
    emptyText: isStudent ? 'Phòng bạn chưa có thiết bị nào được ghi nhận (hoặc bạn chưa có phòng)' : 'Không có thiết bị nào',
    row: rowHtml, skeleton: () => UI.skeletonRow(cols),
    fetch: (offset, limit) => Http.get('/api/equipment/page', { q: state.q, roomId: state.roomId, status: state.status, offset, limit }),
    onSummary: renderSummary
  });
  const load = () => paged.reload(true);
  const find = id => paged.find(id);

  const roomOptions = selected => `<option value="">Trong kho (chưa phân bổ)</option>` + state.rooms.map(r =>
    `<option value="${r.id}" ${r.id == selected ? 'selected' : ''}>${UI.esc(r.roomCode)}</option>`).join('');
  const form = (e = {}) => `<div class="row g-3">
    ${UI.field('Mã thiết bị', `<input name="equipmentCode" class="form-control text-uppercase" maxlength="30" value="${UI.esc(e.equipmentCode || '')}" placeholder="Để trống để tự sinh">`, 4)}
    ${UI.field('Tên thiết bị', `<input name="name" class="form-control" maxlength="100" value="${UI.esc(e.name || '')}" required>`, 8)}
    ${UI.field('Phân bổ về phòng', `<select name="roomId" class="form-select">${roomOptions(e.roomId)}</select>`, 4)}
    ${UI.field('Số lượng', `<input name="quantity" type="number" min="0" class="form-control" value="${e.quantity ?? 1}" required>`, 4)}
    ${UI.field('Giá trị mỗi chiếc (₫)', `<input name="unitValue" type="number" min="0" step="1000" class="form-control" value="${e.unitValue ?? 0}">`, 4)}
    ${UI.field('Tình trạng', `<select name="status" class="form-select">${UI.options('equipment', e.status || 'GOOD')}</select>`, 4)}
    ${UI.field('Ghi chú', `<input name="note" class="form-control" maxlength="500" value="${UI.esc(e.note || '')}">`, 8)}
  </div>`;
  const body = d => ({ equipmentCode: d.equipmentCode || null, name: d.name, roomId: d.roomId ? Number(d.roomId) : null,
    quantity: Number(d.quantity), unitValue: d.unitValue === '' ? null : Number(d.unitValue), status: d.status, note: d.note || null });

  const openCreate = () => UI.modal({ title: 'Thêm thiết bị', submitText: 'Thêm', size: 'modal-lg', body: form(),
    onSubmit: async d => { const e = await Http.post('/api/equipment', body(d)); UI.toast(`Đã thêm ${e.equipmentCode}`); paged.reload(); } });
  const openEdit = e => UI.modal({ title: `Sửa thiết bị ${e.equipmentCode}`, size: 'modal-lg', body: form(e),
    onSubmit: async d => { paged.replace(e.id, await Http.put(`/api/equipment/${e.id}`, body(d))); UI.toast('Đã cập nhật thiết bị'); } });
  const openStatus = e => UI.modal({
    title: `Tình trạng ${e.name} (${e.equipmentCode})`, submitText: 'Lưu',
    body: `<div class="row g-3">${UI.field('Tình trạng', `<select name="status" class="form-select">${UI.options('equipment', e.status)}</select>`, 6)}
      ${UI.field('Ghi chú', '<input name="note" class="form-control" maxlength="500">', 6)}</div>`,
    onSubmit: async d => { paged.replace(e.id, await Http.post(`/api/equipment/${e.id}/status`, { status: d.status, note: d.note || null })); UI.toast('Đã cập nhật tình trạng'); }
  });
  const confirmDelete = e => UI.modal({ title: `Xóa ${e.equipmentCode}`, submitText: 'Xóa', submitClass: 'btn-danger',
    body: '<p class="mb-0">Xóa khi nhập nhầm. Thiết bị hết dùng nên chuyển sang <b>Đã thanh lý</b> để giữ lịch sử.</p>',
    onSubmit: async () => { await Http.del(`/api/equipment/${e.id}`); UI.toast('Đã xóa'); load(); } });
  // Sinh viên báo hỏng → tạo yêu cầu sửa chữa loại "Thiết bị", nhân viên phụ trách tòa nhận thông báo
  const openReport = e => UI.modal({
    title: `Báo hỏng: ${e.name}`, submitText: 'Gửi báo hỏng', submitClass: 'btn-danger',
    body: UI.field('Mô tả hư hỏng', '<textarea name="description" class="form-control" rows="3" maxlength="2000" required></textarea>'),
    onSubmit: async d => {
      const r = await Http.post('/api/maintenance-requests', { title: `Hỏng ${e.name} (${e.equipmentCode})`, category: 'EQUIPMENT', description: d.description, imageUrl: null });
      UI.toast(`Đã gửi yêu cầu ${r.requestCode}`);
    }
  });

  tbody.addEventListener('click', ev => {
    const b = ev.target.closest('[data-act]');
    if (!b) return;
    ({ edit: openEdit, status: openStatus, delete: confirmDelete, report: openReport })[b.dataset.act](find(b.dataset.id));
  });
  if (!isStudent) {
    root.querySelector('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); paged.reload(); }, 350);
    root.querySelector('#fRoom').onchange = e => { state.roomId = e.target.value; paged.reload(); };
    root.querySelector('#sTabs').onclick = e => { const b = e.target.closest('[data-st]'); if (b) { state.status = b.dataset.st; paged.reload(); } };
    Http.get('/api/lookups/rooms').then(rooms => {
      state.rooms = rooms;
      root.querySelector('#fRoom').innerHTML = '<option value="">Tất cả phòng</option><option value="0">Trong kho</option>'
        + rooms.map(r => `<option value="${r.id}">${UI.esc(r.roomCode)}</option>`).join('');
    }).catch(() => {});
  }
  if (canManage) root.querySelector('#btnAdd').onclick = openCreate;
  paged.reload();
})();
