(() => {
  const user = Layout.mount('violations', 'Quản lý vi phạm');
  if (!user) return;
  const root = document.getElementById('content');
  const isStudent = user.role === 'student';
  const canManage = can('violations.manage');
  const state = { status: '', q: '' };
  let focusId = DeepLink.take('id');
  const RULES = ['Về ký túc xá sau giờ quy định', 'Sử dụng thiết bị điện công suất lớn', 'Gây mất trật tự, ồn ào',
    'Đưa người lạ vào phòng không đăng ký', 'Hút thuốc, uống rượu bia trong KTX', 'Không giữ vệ sinh phòng ở',
    'Làm hư hỏng, mất tài sản KTX', 'Tự ý chuyển phòng, đổi giường'];

  root.innerHTML = `
    ${isStudent ? '<div class="alert alert-light border small"><i class="bi bi-info-circle me-1"></i>Danh sách vi phạm nội quy của bạn do ban quản lý ghi nhận. Liên hệ cán bộ phụ trách tòa nếu có thắc mắc.</div>' : ''}
    <div class="row g-3 mb-3" id="summary"></div>
    <div class="card-x">
      ${isStudent ? '' : `<div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
        <div class="d-flex flex-wrap gap-2">
          <div class="input-group" style="max-width:280px"><span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" placeholder="MSSV, họ tên, mã VP, nội quy..."></div>
        </div>
        ${canManage ? '<button class="btn btn-primary" id="btnAdd"><i class="bi bi-plus-lg me-1"></i>Ghi nhận vi phạm</button>' : ''}
      </div>`}
      ${isStudent ? '' : '<div class="d-flex flex-wrap gap-2 mb-3" id="sTabs"></div>'}
      <div class="table-responsive il-scroll" id="scroller"><table class="table table-x align-middle">
        <thead><tr><th>Mã VP</th><th>Ngày</th>${isStudent ? '' : '<th>Sinh viên</th>'}<th>Nội quy vi phạm</th><th>Hình thức xử lý</th><th>Trạng thái</th><th>Người ghi nhận</th>${isStudent ? '' : '<th class="text-end">Thao tác</th>'}</tr></thead>
        <tbody id="tbody"></tbody></table></div>
      <div class="d-flex flex-wrap justify-content-between align-items-center mt-3 gap-2">
        <div class="text-muted small" id="count"></div>
        <nav><ul class="pagination pagination-sm mb-0" id="pager"></ul></nav>
      </div>
    </div>
    <datalist id="ruleList">${RULES.map(r => `<option value="${UI.esc(r)}">`).join('')}</datalist>`;

  const tbody = root.querySelector('#tbody');
  const cols = isStudent ? 6 : 8;

  const rowHtml = v => `<tr data-row-id="${v.id}" class="il-row-enter">
      <td class="fw-semibold text-nowrap">${UI.esc(v.violationCode)}</td>
      <td class="text-nowrap">${UI.date(v.violationDate)}</td>
      ${isStudent ? '' : `<td>${UI.esc(v.studentName)}<div class="small text-muted">${UI.esc(v.studentCode)}${v.roomCode ? ' · ' + UI.esc(v.roomCode) : ''}</div></td>`}
      <td>${UI.esc(v.ruleViolated)}${v.description ? `<div class="small text-muted">${UI.esc(v.description)}</div>` : ''}</td>
      <td class="small">${UI.esc(v.penalty || '—')}</td>
      <td>${UI.badge('violation', v.status)}${v.resolutionNote ? `<div class="small text-muted">${UI.esc(v.resolutionNote)}</div>` : ''}</td>
      <td class="small">${UI.esc(v.recordedBy)}<div class="text-muted">${UI.datetime(v.createdAt)}</div></td>
      ${isStudent ? '' : `<td class="text-end text-nowrap">${canManage && v.status === 'PENDING' ? `
        <button class="btn btn-sm btn-outline-success" data-act="resolve" data-id="${v.id}"><i class="bi bi-check-lg"></i> Đã xử lý</button>
        <button class="btn btn-sm btn-light" data-act="edit" data-id="${v.id}" title="Sửa"><i class="bi bi-pencil-square text-primary"></i></button>
        <button class="btn btn-sm btn-light" data-act="delete" data-id="${v.id}" title="Xóa"><i class="bi bi-trash text-danger"></i></button>` : ''}</td>`}
    </tr>`;

  const renderSummary = sum => {
    const by = sum.byStatus || {}, all = sum.all || 0, pending = by.PENDING || 0;
    root.querySelector('#summary').innerHTML = `
      <div class="col-md-4">${UI.stat('bi-exclamation-octagon-fill', 'g3', all.toLocaleString('vi-VN'), isStudent ? 'Vi phạm của bạn' : 'Vi phạm (theo tìm kiếm)')}</div>
      <div class="col-md-4">${UI.stat('bi-hourglass-split', 'g4', pending.toLocaleString('vi-VN'), 'Chưa xử lý')}</div>
      <div class="col-md-4">${UI.stat('bi-check2-circle', 'g2', (all - pending).toLocaleString('vi-VN'), 'Đã xử lý')}</div>`;
    const tabs = root.querySelector('#sTabs');
    if (tabs) tabs.innerHTML = UI.statusTabs('violation', state.status, by, all);
  };

  const paged = PagedList.create({
    scroller: root.querySelector('#scroller'), body: tbody, pager: root.querySelector('#pager'), count: root.querySelector('#count'),
    cols, size: 100, rowHeight: 66, unit: 'vi phạm', emptyText: isStudent ? 'Bạn không có vi phạm nào 🎉' : 'Không có vi phạm nào',
    row: rowHtml, skeleton: () => UI.skeletonRow(cols),
    fetch: (offset, limit) => Http.get('/api/violations/page', { status: state.status, q: state.q, offset, limit }),
    onSummary: renderSummary,
    onLoad: () => { if (focusId) { DeepLink.highlight(tbody, focusId); focusId = null; } }
  });
  const load = () => paged.reload(true);
  const find = id => paged.find(id);

  const form = (v = {}) => `<div class="row g-3">
    ${UI.field('Sinh viên', v.id
      ? `<input class="form-control" value="${UI.esc(v.studentName)} (${UI.esc(v.studentCode)})" disabled><input type="hidden" name="studentId" value="${v.studentId}">`
      : UI.studentPicker('studentId'), 8)}
    ${UI.field('Ngày vi phạm', `<input name="violationDate" type="date" class="form-control" value="${v.violationDate || UI.today()}" max="${UI.today()}" required>`, 4)}
    ${UI.field('Nội quy vi phạm', `<input name="ruleViolated" class="form-control" list="ruleList" maxlength="200" value="${UI.esc(v.ruleViolated || '')}" required>`, 12)}
    ${UI.field('Mô tả', `<textarea name="description" class="form-control" rows="2" maxlength="1000">${UI.esc(v.description || '')}</textarea>`, 12)}
    ${UI.field('Hình thức xử lý', `<input name="penalty" class="form-control" maxlength="255" value="${UI.esc(v.penalty || '')}" placeholder="VD: Nhắc nhở, cảnh cáo, bồi thường...">`, 12)}
  </div>`;
  const body = d => ({ studentId: Number(d.studentId), violationDate: d.violationDate, ruleViolated: d.ruleViolated,
    description: d.description || null, penalty: d.penalty || null });

  const openCreate = () => UI.modal({
    title: 'Ghi nhận vi phạm', submitText: 'Lưu & thông báo sinh viên', size: 'modal-lg', body: form(),
    onShown: m => UI.bindStudentPicker(m.el),
    onSubmit: async d => {
      if (!d.studentId) throw new Error('Hãy tìm và chọn sinh viên trong danh sách gợi ý');
      const v = await Http.post('/api/violations', body(d)); UI.toast(`Đã ghi nhận ${v.violationCode}`); paged.reload();
    }
  });
  const openEdit = v => UI.modal({
    title: `Sửa vi phạm ${v.violationCode}`, size: 'modal-lg', body: form(v),
    onSubmit: async d => { paged.replace(v.id, await Http.put(`/api/violations/${v.id}`, body(d))); UI.toast('Đã cập nhật'); }
  });
  const openResolve = v => UI.modal({
    title: `Xử lý xong ${v.violationCode}`, submitText: 'Đánh dấu đã xử lý', submitClass: 'btn-success',
    body: UI.field('Kết quả xử lý', '<textarea name="note" class="form-control" rows="2" maxlength="1000" placeholder="VD: Sinh viên đã ký cam kết"></textarea>'),
    onSubmit: async d => { paged.replace(v.id, await Http.post(`/api/violations/${v.id}/resolve`, { note: d.note || null })); UI.toast('Đã đánh dấu đã xử lý'); }
  });
  const confirmDelete = v => UI.modal({
    title: `Xóa vi phạm ${v.violationCode}`, submitText: 'Xóa', submitClass: 'btn-danger',
    body: '<p class="mb-0">Chỉ xóa khi ghi nhận nhầm. Bạn chắc chắn?</p>',
    onSubmit: async () => { await Http.del(`/api/violations/${v.id}`); UI.toast('Đã xóa'); load(); }
  });

  tbody.addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (!b) return;
    ({ edit: openEdit, resolve: openResolve, delete: confirmDelete })[b.dataset.act](find(b.dataset.id));
  });
  if (!isStudent) {
    root.querySelector('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); paged.reload(); }, 350);
    root.querySelector('#sTabs').onclick = e => { const b = e.target.closest('[data-st]'); if (b) { state.status = b.dataset.st; paged.reload(); } };
  }
  if (canManage) root.querySelector('#btnAdd').onclick = openCreate;
  paged.reload();
})();
