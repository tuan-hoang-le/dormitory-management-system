(() => {
  const user = Layout.mount('requests', 'Sự cố & yêu cầu sửa chữa');
  if (!user) return;
  const isStaff = user.role !== 'student';         // xem yêu cầu của mọi sinh viên (trong khu phụ trách)
  const canHandle = can('requests.handle');        // nhân viên: tự nhận, từ chối, cập nhật, hoàn tất
  const isAdmin = can('requests.assignOthers');    // quản trị viên: giao việc, đổi người phụ trách
  const root = document.getElementById('content');
  const state = { status: '', category: '', q: '', from: '', to: '', mine: false, sort: 'newest', staff: [], residence: null };
  const PRIORITY_RANK = { HIGH: 3, MEDIUM: 2, LOW: 1 };
  let focusId = DeepLink.take('id');

  root.innerHTML = `
    <div class="alert alert-info d-none" id="residence"></div>
    <div class="card-x">
      <div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
        <div class="d-flex flex-wrap gap-2">
          ${isStaff ? `<div class="input-group" style="max-width:260px"><span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" placeholder="Mã YC, phòng, sinh viên..."></div>` : ''}
          <select id="fCat" class="form-select" style="width:auto">${UI.options('category', '', 'Tất cả loại sự cố')}</select>
          <input id="fFrom" type="date" class="form-control" style="width:auto" title="Gửi từ ngày">
          <input id="fTo" type="date" class="form-control" style="width:auto" title="Đến ngày">
          <select id="fSort" class="form-select" style="width:auto"><option value="newest">Mới nhất</option><option value="oldest">Cũ nhất</option><option value="priority">Ưu tiên cao trước</option></select>
          ${isStaff ? '<div class="form-check align-self-center ms-1"><input class="form-check-input" type="checkbox" id="fMine"><label class="form-check-label" for="fMine">Việc của tôi</label></div>' : ''}
        </div>
        ${isStaff ? '' : '<button class="btn btn-primary" id="btnAdd"><i class="bi bi-plus-lg me-1"></i>Gửi yêu cầu</button>'}
      </div>
      <div class="d-flex flex-wrap gap-2 mb-3" id="sTabs"></div>
      <div class="table-responsive il-scroll" id="scroller"><table class="table table-x">
        <thead><tr><th>Mã YC</th><th>Ngày gửi</th>${isStaff ? '<th>Sinh viên</th>' : ''}<th>Phòng</th><th>Tiêu đề</th><th>Loại</th><th>Ưu tiên</th><th>Phụ trách</th><th>Trạng thái</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="tbody"></tbody></table></div>
      <div class="d-flex flex-wrap justify-content-between align-items-center mt-3 gap-2">
        <div class="text-muted small" id="count"></div>
        <nav><ul class="pagination pagination-sm mb-0" id="pager"></ul></nav>
      </div>
    </div>`;

  const $ = s => root.querySelector(s);
  const cols = isStaff ? 10 : 9;
  const canWork = r => r.status === 'IN_PROGRESS' && canHandle && r.assignedToId === user.id;

  const actions = r => {
    const b = (act, icon, title, cls = 'text-primary') => `<button class="btn btn-sm btn-light" data-act="${act}" data-id="${r.id}" title="${title}"><i class="bi ${icon} ${cls}"></i></button>`;
    let html = b('view', 'bi-eye', 'Chi tiết & lịch sử');
    if (!isStaff) return html + (r.status === 'PENDING' ? b('cancel', 'bi-x-circle', 'Hủy yêu cầu', 'text-danger') : '');
    if (r.status === 'PENDING' && canHandle) html += b('accept', 'bi-check2-circle', 'Tự nhận xử lý', 'text-success') + b('reject', 'bi-slash-circle', 'Từ chối', 'text-danger');
    if (r.status === 'PENDING' && isAdmin) html += b('accept', 'bi-person-plus', 'Giao việc cho nhân viên', 'text-success');
    if (canWork(r)) html += b('progress', 'bi-journal-plus', 'Cập nhật tiến độ') + b('resolve', 'bi-patch-check', 'Hoàn tất', 'text-success');
    if (r.status === 'IN_PROGRESS' && isAdmin) html += b('reassign', 'bi-person-gear', 'Đổi người phụ trách');
    return html;
  };

  const rowHtml = r => `<tr data-row-id="${r.id}" class="il-row-enter">
        <td class="fw-semibold text-nowrap">${UI.esc(r.requestCode)}</td>
        <td class="text-nowrap">${UI.datetime(r.createdAt)}</td>
        ${isStaff ? `<td>${UI.esc(r.studentName)}<div class="small text-muted">${UI.esc(r.studentCode)}</div></td>` : ''}
        <td>${UI.esc(r.roomCode)}</td>
        <td>${UI.esc(r.title)}</td>
        <td>${UI.badge('category', r.category)}</td>
        <td>${UI.badge('priority', r.priority)}</td>
        <td class="small">${UI.esc(r.assignedToName || '—')}</td>
        <td>${UI.badge('request', r.status)}</td>
        <td class="text-end text-nowrap">${actions(r)}</td></tr>`;

  const paged = PagedList.create({
    scroller: $('#scroller'), body: $('#tbody'), pager: $('#pager'), count: $('#count'),
    cols, size: 100, rowHeight: 58, unit: 'yêu cầu', emptyText: 'Không có yêu cầu phù hợp',
    row: rowHtml, skeleton: () => UI.skeletonRow(cols),
    fetch: (offset, limit) => Http.get('/api/maintenance-requests/page', { status: state.status, category: state.category, q: state.q, from: state.from, to: state.to, mine: state.mine, sort: state.sort, offset, limit }),
    onSummary: sum => { $('#sTabs').innerHTML = UI.statusTabs('request', state.status, sum.byStatus, sum.all); },
    onLoad: () => { if (focusId) { const id = focusId; focusId = null; openDetail(paged.find(id) || { id, requestCode: '' }); } }
  });
  const load = () => paged.reload(true);

  const staffOptions = (selected, onlySelected = false) => state.staff.filter(s => !onlySelected || s.id === selected).map(s => `<option value="${s.id}" ${s.id === selected ? 'selected' : ''}>${UI.esc(s.fullName)}${s.role === 'ADMIN' ? ' (QTV)' : ''}</option>`).join('');

  const openCreate = () => {
    const res = state.residence;
    if (!res || !res.roomId) { UI.toast('Bạn chưa có phòng đang cư trú nên chưa thể gửi yêu cầu', 'error'); return; }
    UI.modal({
      title: 'Gửi yêu cầu sửa chữa', submitText: 'Gửi yêu cầu', size: 'modal-lg',
      body: `<div class="row g-3">
        <div class="col-12 small text-muted">Sinh viên <b>${UI.esc(res.fullName)}</b> (${UI.esc(res.studentCode)}) · Phòng <b>${UI.esc(res.roomCode)}</b></div>
        ${UI.field('Loại sự cố', `<select name="category" class="form-select" required>${UI.options('category', 'ELECTRICAL')}</select>`, 4)}
        ${UI.field('Tiêu đề', '<input name="title" class="form-control" maxlength="200" required>', 8)}
        ${UI.field('Mô tả sự cố', '<textarea name="description" class="form-control" rows="4" maxlength="2000" required></textarea>')}
        ${UI.field('Link ảnh minh họa (nếu có)', '<input name="imageUrl" type="url" pattern="https?://.+" class="form-control" maxlength="500" placeholder="https://...">')}
      </div>`,
      onSubmit: async d => {
        const r = await Http.post('/api/maintenance-requests', { ...d, imageUrl: d.imageUrl || null });
        UI.toast(`Đã gửi yêu cầu ${r.requestCode}`);
        load();
      }
    });
  };

  const simple = (r, { title, submitText, submitClass, body, url, map, done }) => UI.modal({
    title: `${title} ${r.requestCode}`, submitText, submitClass,
    body: `<div class="row g-3"><div class="col-12 small text-muted">${UI.esc(r.title)} · Phòng ${UI.esc(r.roomCode)} · ${UI.esc(r.studentName)}</div>${body}</div>`,
    onSubmit: async d => { await Http.post(`/api/maintenance-requests/${r.id}/${url}`, map ? map(d) : d); UI.toast(done); load(); }
  });

  const openAccept = r => simple(r, {
    title: isAdmin ? 'Giao việc' : 'Tự nhận xử lý', submitText: isAdmin ? 'Giao việc' : 'Tiếp nhận', submitClass: 'btn-success', url: 'accept', done: isAdmin ? 'Đã giao việc cho nhân viên' : 'Đã tiếp nhận',
    body: UI.field('Mức độ ưu tiên', `<select name="priority" class="form-select">${UI.options('priority', 'MEDIUM')}</select>`, 6)
      + UI.field('Nhân viên phụ trách', (isAdmin ? `<select name="assignedTo" class="form-select" required>${staffOptions(null)}</select><div class="form-text">Chỉ giao cho nhân viên phụ trách tòa của phòng này</div>` : `<select name="assignedTo" class="form-select" disabled>${staffOptions(user.id, true)}</select><div class="form-text">Nhân viên tự nhận xử lý; phân công cho người khác do quản trị viên thực hiện</div>`), 6)
      + UI.field('Ghi chú', '<input name="note" class="form-control" maxlength="2000">'),
    map: d => ({ priority: d.priority, assignedTo: isAdmin ? Number(d.assignedTo) : null, note: d.note || null })
  });
  const openReject = r => simple(r, {
    title: 'Từ chối', submitText: 'Từ chối', submitClass: 'btn-danger', url: 'reject', done: 'Đã từ chối yêu cầu',
    body: UI.field('Lý do từ chối', '<textarea name="reason" class="form-control" rows="3" maxlength="500" required></textarea>')
  });
  const openProgress = r => simple(r, {
    title: 'Cập nhật tiến độ', submitText: 'Lưu tiến độ', url: 'progress', done: 'Đã cập nhật tiến độ',
    body: UI.field('Công việc đã thực hiện / kết quả kiểm tra', '<textarea name="note" class="form-control" rows="3" maxlength="2000" required></textarea>')
  });
  const openResolve = r => simple(r, {
    title: 'Hoàn tất', submitText: 'Đánh dấu đã giải quyết', submitClass: 'btn-success', url: 'resolve', done: 'Yêu cầu đã được giải quyết',
    body: UI.field('Kết quả xử lý', '<textarea name="resolutionNote" class="form-control" rows="3" maxlength="2000" required></textarea>')
      + '<div class="col-12 small text-muted">Nếu sự cố khiến phòng không thể sử dụng, hãy chuyển phòng sang bảo trì ở chức năng Quản lý phòng.</div>'
  });
  const openReassign = r => simple(r, {
    title: 'Đổi người phụ trách', submitText: 'Lưu', url: 'reassign', done: 'Đã đổi người phụ trách',
    body: UI.field('Nhân viên phụ trách mới', `<select name="assignedTo" class="form-select">${staffOptions(r.assignedToId)}</select>`, 6)
      + UI.field('Ghi chú', '<input name="note" class="form-control" maxlength="2000">', 6),
    map: d => ({ assignedTo: Number(d.assignedTo), note: d.note || null })
  });
  const openCancel = r => UI.modal({
    title: `Hủy yêu cầu ${r.requestCode}`, submitText: 'Hủy yêu cầu', submitClass: 'btn-danger',
    body: '<p class="mb-0">Chỉ hủy được khi nhân viên chưa tiếp nhận. Bạn chắc chắn muốn hủy?</p>',
    onSubmit: async () => { await Http.post(`/api/maintenance-requests/${r.id}/cancel`); UI.toast('Đã hủy yêu cầu'); load(); }
  });

  const openDetail = async r => {
    const m = UI.modal({ title: `Yêu cầu ${r.requestCode}`, size: 'modal-lg', body: '<div class="text-center py-4"><span class="spinner-border"></span></div>' });
    try {
      const d = await Http.get(`/api/maintenance-requests/${r.id}`);
      const x = d.request;
      m.setBody(`
        <div class="row g-3 mb-3">
          <div class="col-md-8"><div class="small text-muted">Tiêu đề</div><div class="fw-semibold">${UI.esc(x.title)}</div></div>
          <div class="col-md-4"><div class="small text-muted">Trạng thái</div>${UI.badge('request', x.status)}</div>
          <div class="col-md-4"><div class="small text-muted">Sinh viên</div>${UI.esc(x.studentName)} (${UI.esc(x.studentCode)})</div>
          <div class="col-md-2"><div class="small text-muted">Phòng</div>${UI.esc(x.roomCode)}</div>
          <div class="col-md-2"><div class="small text-muted">Loại</div>${UI.badge('category', x.category)}</div>
          <div class="col-md-2"><div class="small text-muted">Ưu tiên</div>${UI.badge('priority', x.priority)}</div>
          <div class="col-md-2"><div class="small text-muted">Phụ trách</div>${UI.esc(x.assignedToName || '—')}</div>
          <div class="col-12"><div class="small text-muted">Mô tả</div><div style="white-space:pre-wrap">${UI.esc(x.description)}</div></div>
          ${x.imageUrl && /^https?:\/\//i.test(x.imageUrl) ? `<div class="col-12"><a href="${UI.esc(x.imageUrl)}" target="_blank" rel="noopener noreferrer"><i class="bi bi-image me-1"></i>Xem ảnh minh họa</a></div>` : ''}
          ${x.resolutionNote ? `<div class="col-12"><div class="alert alert-success py-2 mb-0"><b>Kết quả (${UI.datetime(x.resolvedAt)}):</b> ${UI.esc(x.resolutionNote)}</div></div>` : ''}
          ${x.rejectionReason ? `<div class="col-12"><div class="alert alert-danger py-2 mb-0"><b>Lý do từ chối:</b> ${UI.esc(x.rejectionReason)}</div></div>` : ''}
        </div>
        <h6 class="fw-bold">Lịch sử xử lý</h6>
        <table class="table table-x table-sm"><thead><tr><th>Thời điểm</th><th>Người cập nhật</th><th>Trạng thái</th><th>Ghi chú</th></tr></thead>
          <tbody>${d.history.map(h => `<tr><td class="text-nowrap">${UI.datetime(h.createdAt)}</td><td>${UI.esc(h.updatedBy)}</td>
            <td class="text-nowrap">${h.oldStatus && h.oldStatus !== h.newStatus ? UI.badge('request', h.oldStatus) + ' → ' : ''}${UI.badge('request', h.newStatus)}</td>
            <td class="small">${UI.esc(h.note || '')}</td></tr>`).join('')}</tbody></table>`);
    } catch (e) {
      m.error(e.message);
    }
  };

  const handlers = { view: openDetail, accept: openAccept, reject: openReject, progress: openProgress, resolve: openResolve, reassign: openReassign, cancel: openCancel };
  $('#tbody').addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (b) handlers[b.dataset.act](paged.find(b.dataset.id));
  });
  if ($('#fQ')) $('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); paged.reload(); }, 350);
  $('#sTabs').onclick = e => { const b = e.target.closest('[data-st]'); if (b) { state.status = b.dataset.st; paged.reload(); } };
  $('#fCat').onchange = e => { state.category = e.target.value; paged.reload(); };
  $('#fFrom').onchange = e => { state.from = e.target.value; paged.reload(); };
  $('#fTo').onchange = e => { state.to = e.target.value; paged.reload(); };
  $('#fSort').onchange = e => { state.sort = e.target.value; paged.reload(); };
  if ($('#fMine')) $('#fMine').onchange = e => { state.mine = e.target.checked; paged.reload(); };
  if ($('#btnAdd')) $('#btnAdd').onclick = openCreate;

  (async () => {
    try {
      if (isStaff) state.staff = await Http.get('/api/lookups/staff');
      else {
        state.residence = await Http.get('/api/lookups/my-residence');
        const box = $('#residence');
        box.classList.remove('d-none');
        box.innerHTML = state.residence.roomId
          ? `<i class="bi bi-house-door me-2"></i>Bạn đang cư trú tại phòng <b>${UI.esc(state.residence.roomCode)}</b> từ ${UI.date(state.residence.since)}. Yêu cầu sửa chữa sẽ được gửi cho phòng này.`
          : '<i class="bi bi-info-circle me-2"></i>Bạn chưa có phòng đang cư trú nên chưa thể gửi yêu cầu sửa chữa.';
        if (!state.residence.roomId) $('#btnAdd').disabled = true;
      }
    } catch (e) { UI.toast(e.message, 'error'); }
    load();
  })();
})();
