(() => {
  const user = Layout.mount('contracts', 'Quản lý hợp đồng');
  if (!user) return;
  const isStaff = can('contracts.viewAll');
  // Quản trị viên kết thúc/hủy trực tiếp; nhân viên gửi đề xuất để quản trị viên duyệt.
  const canTerminate = can('contracts.terminate') || can('contracts.propose');
  const canCancel = can('contracts.cancel') || can('contracts.propose');
  const proposeOnly = !can('contracts.terminate') && can('contracts.propose');
  const root = document.getElementById('content');
  const state = { q: '', status: '', expiring: false, rows: [] };
  let focusId = DeepLink.take('id');

  root.innerHTML = `
    <div class="alert alert-warning d-none" id="expAlert"></div>
    <div class="card-x">
      <div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
        <div class="d-flex flex-wrap gap-2">
          <div class="input-group" style="max-width:300px">
            <span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" placeholder="Mã HĐ, mã SV, họ tên...">
          </div>
          <select id="fStatus" class="form-select" style="width:auto">${UI.options('contract', '', 'Tất cả trạng thái')}</select>
          <div class="form-check align-self-center ms-1">
            <input class="form-check-input" type="checkbox" id="fExp"><label class="form-check-label" for="fExp">Sắp hết hạn (≤ 30 ngày)</label>
          </div>
        </div>
        ${isStaff ? '<button class="btn btn-primary" id="btnAdd"><i class="bi bi-plus-lg me-1"></i>Tạo hợp đồng</button>' : ''}
      </div>
      <div class="table-responsive"><table class="table table-x">
        <thead><tr><th>Mã HĐ</th><th>Sinh viên</th><th>Phòng</th><th>Thời hạn</th><th class="text-end">Tiền phòng/tháng</th><th>Còn lại</th><th>Trạng thái</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="tbody">${UI.loading(8)}</tbody></table></div>
      <div class="text-muted small mt-2" id="count"></div>
    </div>`;

  const tbody = root.querySelector('#tbody');
  const nextDay = d => { const x = new Date(`${d}T00:00:00Z`); x.setUTCDate(x.getUTCDate() + 1); return x.toISOString().slice(0, 10); };

  const remaining = c => {
    if (c.daysRemaining === null || c.daysRemaining === undefined) return '<span class="text-muted">—</span>';
    if (c.daysRemaining < 0) return '<span class="text-muted">Quá hạn</span>';
    return `<span class="${c.expiringSoon ? 'text-danger fw-semibold' : ''}">${c.daysRemaining} ngày${c.expiringSoon ? ' <i class="bi bi-exclamation-triangle-fill"></i>' : ''}</span>`;
  };

  const actions = c => {
    const b = (act, icon, title, cls = 'text-primary') => `<button class="btn btn-sm btn-light" data-act="${act}" data-id="${c.id}" title="${title}"><i class="bi ${icon} ${cls}"></i></button>`;
    let html = b('view', 'bi-eye', 'Chi tiết');
    if (!isStaff) return html;
    if (c.status === 'DRAFT' || (c.status === 'ACTIVE' && can('contracts.editActiveFee'))) html += b('edit', 'bi-pencil-square', 'Chỉnh sửa');
    if (c.status === 'DRAFT' && !c.signedAt) html += b('sign', 'bi-pen', 'Xác nhận ký', 'text-success');
    if (c.status === 'ACTIVE') html += b('extend', 'bi-calendar-plus', 'Gia hạn', 'text-success');
    if (c.status === 'ACTIVE' && canTerminate) html += b('terminate', proposeOnly ? 'bi-send' : 'bi-x-octagon', proposeOnly ? 'Đề xuất kết thúc hợp đồng' : 'Kết thúc hợp đồng', 'text-danger');
    if (c.status === 'DRAFT' && canCancel) html += b('cancel', proposeOnly ? 'bi-send' : 'bi-trash', proposeOnly ? 'Đề xuất hủy bản nháp' : 'Hủy bản nháp', 'text-danger');
    return html;
  };

  const render = () => {
    const rows = state.rows;
    tbody.innerHTML = rows.map(c => `<tr>
        <td class="fw-semibold">${UI.esc(c.contractCode)}</td>
        <td>${UI.esc(c.studentName)}<div class="small text-muted">${UI.esc(c.studentCode)}</div></td>
        <td>${UI.esc(c.roomCode || '—')}</td>
        <td class="text-nowrap">${UI.date(c.startDate)} → ${UI.date(c.endDate)}</td>
        <td class="text-end">${UI.money(c.monthlyFee)}</td>
        <td>${remaining(c)}</td>
        <td>${UI.badge('contract', c.status)}${c.status === 'DRAFT' && c.signedAt ? '<div class="small text-muted">Đã ký, chờ hiệu lực</div>' : ''}${c.needsFollowUp ? '<div class="small text-danger">Vẫn đang ở phòng, cần lập HĐ mới hoặc trả phòng</div>' : ''}</td>
        <td class="text-end text-nowrap">${actions(c)}</td></tr>`).join('') || UI.empty(8);
    root.querySelector('#count').textContent = `${rows.length} hợp đồng`;
  };

  const load = async () => {
    tbody.innerHTML = UI.loading(8);
    try {
      state.rows = await Http.get('/api/contracts', { q: state.q, status: state.status, expiring: state.expiring });
      render();
      if (focusId) { const id = focusId; focusId = null; openDetail(find(id) || { id, contractCode: '' }); }
      if (isStaff && !state.expiring && !state.status && !state.q) {
        const exp = state.rows.filter(c => c.expiringSoon);
        const follow = state.rows.filter(c => c.needsFollowUp);
        const alert = root.querySelector('#expAlert');
        const list = arr => arr.map(c => UI.esc(`${c.contractCode} (${c.studentName})`)).join(', ');
        alert.classList.toggle('d-none', !exp.length && !follow.length);
        alert.innerHTML = [
          exp.length ? `<div><i class="bi bi-alarm me-2"></i>Có <b>${exp.length}</b> hợp đồng sắp hết hạn trong 30 ngày: ${list(exp)}</div>` : '',
          follow.length ? `<div class="mt-1"><i class="bi bi-exclamation-octagon me-2"></i>Có <b>${follow.length}</b> hợp đồng đã hết hạn nhưng sinh viên vẫn đang ở phòng: ${list(follow)}</div>` : ''
        ].join('');
      }
    } catch (e) {
      tbody.innerHTML = UI.errorRow(8, e.message);
    }
  };

  const find = id => state.rows.find(c => c.id == id);

  const openCreate = async () => {
    let students = [];
    try { students = (await Http.get('/api/lookups/students')).filter(s => s.roomCode && s.status === 'ACTIVE'); }
    catch (e) { UI.toast(e.message, 'error'); return; }
    UI.modal({
      title: 'Tạo hợp đồng', submitText: 'Tạo bản nháp', size: 'modal-lg',
      body: `<div class="row g-3">
        ${UI.field('Sinh viên đã được phân phòng', `<select name="studentId" class="form-select" required><option value="">-- Chọn sinh viên --</option>
          ${students.map(s => `<option value="${s.id}">${UI.esc(s.fullName)} (${UI.esc(s.studentCode)}) - phòng ${UI.esc(s.roomCode)}</option>`).join('')}</select>`, 12,
          students.length ? '' : 'Chưa có sinh viên nào được phân phòng (chức năng 4.4).')}
        ${UI.field('Mã hợp đồng', '<input name="contractCode" class="form-control" maxlength="30" placeholder="Để trống để hệ thống tự sinh">', 6)}
        ${UI.field('Tiền phòng hằng tháng (₫)', '<input name="monthlyFee" type="number" min="0" step="1000" class="form-control" required>', 6)}
        ${UI.field('Ngày bắt đầu', `<input name="startDate" type="date" class="form-control" value="${UI.today()}" required>`, 6)}
        ${UI.field('Ngày kết thúc', '<input name="endDate" type="date" class="form-control" required>', 6)}
      </div>`,
      onSubmit: async d => {
        if (d.endDate < d.startDate) throw new Error('Ngày kết thúc phải lớn hơn hoặc bằng ngày bắt đầu');
        const c = await Http.post('/api/contracts', { ...d, studentId: Number(d.studentId), monthlyFee: Number(d.monthlyFee), contractCode: d.contractCode || null });
        UI.toast(`Đã tạo hợp đồng ${c.contractCode} (bản nháp)`);
        load();
      }
    });
  };

  const openEdit = c => {
    const draft = c.status === 'DRAFT';
    const dis = draft ? '' : 'disabled';
    UI.modal({
      title: `Cập nhật hợp đồng ${c.contractCode}`,
      body: `<div class="row g-3">
        ${draft ? '' : '<div class="col-12"><div class="alert alert-info py-2 mb-0 small">Hợp đồng đang hiệu lực chỉ được điều chỉnh tiền phòng. Thay đổi được lưu vào lịch sử. Muốn đổi thời hạn hãy dùng Gia hạn hoặc Kết thúc.</div></div>'}
        ${UI.field('Mã hợp đồng', `<input name="contractCode" class="form-control" maxlength="30" value="${UI.esc(c.contractCode)}" ${dis}>`, 6)}
        ${UI.field('Tiền phòng hằng tháng (₫)', `<input name="monthlyFee" type="number" min="0" step="1000" class="form-control" value="${c.monthlyFee}" required>`, 6)}
        ${UI.field('Ngày bắt đầu', `<input name="startDate" type="date" class="form-control" value="${c.startDate}" ${dis}>`, 6)}
        ${UI.field('Ngày kết thúc', `<input name="endDate" type="date" class="form-control" value="${c.endDate}" ${dis}>`, 6)}
        ${UI.field('Ghi chú thay đổi', '<input name="note" class="form-control" maxlength="500">')}
      </div>`,
      onSubmit: async d => {
        const body = { monthlyFee: Number(d.monthlyFee), note: d.note || null };
        if (draft) Object.assign(body, { contractCode: d.contractCode, startDate: d.startDate, endDate: d.endDate });
        await Http.put(`/api/contracts/${c.id}`, body);
        UI.toast('Đã cập nhật hợp đồng');
        load();
      }
    });
  };

  const openSign = c => UI.modal({
    title: `Xác nhận ký hợp đồng ${c.contractCode}`, submitText: 'Xác nhận đã ký', submitClass: 'btn-success',
    body: `<p class="mb-1">Sinh viên <b>${UI.esc(c.studentName)}</b> và ký túc xá đã ký hợp đồng?</p>
      <p class="text-muted small mb-0">Nếu đã đến ngày bắt đầu (${UI.date(c.startDate)}), hợp đồng chuyển sang <b>Hiệu lực</b> ngay; nếu chưa, hệ thống tự kích hoạt vào ngày bắt đầu.</p>`,
    onSubmit: async () => {
      const r = await Http.post(`/api/contracts/${c.id}/sign`);
      UI.toast(r.status === 'ACTIVE' ? 'Hợp đồng đã có hiệu lực' : 'Đã ký, hợp đồng sẽ có hiệu lực vào ngày bắt đầu');
      load();
    }
  });

  const openExtend = c => UI.modal({
    title: `Gia hạn hợp đồng ${c.contractCode}`, submitText: 'Gia hạn', submitClass: 'btn-success',
    body: `<div class="row g-3">
      <div class="col-12"><div class="small text-muted">Thời hạn hiện tại: <b>${UI.date(c.startDate)} → ${UI.date(c.endDate)}</b> · Phòng ${UI.esc(c.roomCode || '—')}</div></div>
      ${UI.field('Ngày kết thúc mới', `<input name="newEndDate" type="date" class="form-control" min="${nextDay(c.endDate)}" required>`, 6)}
      ${UI.field('Ghi chú', '<input name="note" class="form-control" maxlength="500" placeholder="Lý do / thỏa thuận gia hạn">', 6)}
    </div>`,
    onSubmit: async d => {
      await Http.post(`/api/contracts/${c.id}/extend`, d);
      UI.toast('Đã gia hạn hợp đồng');
      load();
    }
  });

  const proposeNote = '<div class="col-12"><div class="alert alert-info py-2 small mb-0"><i class="bi bi-send me-1"></i>Bạn là nhân viên: yêu cầu sẽ được gửi thành <b>đề xuất</b> và chỉ thực hiện khi quản trị viên duyệt (theo dõi ở trang Đề xuất & phê duyệt).</div></div>';
  const propose = async (actionType, c, d) => {
    await Http.post('/api/approvals', { actionType, targetId: c.id, reason: d.reason, terminatedDate: d.terminatedDate || null });
    UI.toast('Đã gửi đề xuất, chờ quản trị viên duyệt');
  };

  const openTerminate = c => UI.modal({
    title: `${proposeOnly ? 'Đề xuất kết thúc' : 'Kết thúc'} hợp đồng ${c.contractCode}`,
    submitText: proposeOnly ? 'Gửi đề xuất' : 'Kết thúc hợp đồng', submitClass: 'btn-danger',
    body: `<div class="row g-3">
      <div class="col-12"><div class="alert alert-warning py-2 small mb-0">Hệ thống kiểm tra công nợ trước khi kết thúc. Khi kết thúc, sinh viên được ghi nhận trả phòng ${UI.esc(c.roomCode || '')} và số người ở của phòng được cập nhật.</div></div>
      ${UI.field('Ngày kết thúc thực tế', `<input name="terminatedDate" type="date" class="form-control" value="${UI.today()}" min="${c.startDate}" max="${UI.today()}" required>`, 6)}
      ${UI.field('Lý do kết thúc', '<input name="reason" class="form-control" maxlength="500" required>', 6)}
      ${proposeOnly ? proposeNote : ''}
    </div>`,
    onSubmit: async d => {
      if (proposeOnly) return propose('CONTRACT_TERMINATE', c, d);
      await Http.post(`/api/contracts/${c.id}/terminate`, d);
      UI.toast('Đã kết thúc hợp đồng');
      load();
    }
  });

  const openCancel = c => UI.modal({
    title: `${proposeOnly ? 'Đề xuất hủy' : 'Hủy'} hợp đồng ${c.contractCode}`, submitText: proposeOnly ? 'Gửi đề xuất' : 'Hủy bản nháp', submitClass: 'btn-danger',
    body: `<div class="row g-3">${UI.field('Lý do hủy', `<input name="reason" class="form-control" maxlength="500" ${proposeOnly ? 'required' : ''}>`)}${proposeOnly ? proposeNote : ''}</div>`,
    onSubmit: async d => {
      if (proposeOnly) return propose('CONTRACT_CANCEL', c, d);
      await Http.post(`/api/contracts/${c.id}/cancel`, d);
      UI.toast('Đã hủy hợp đồng bản nháp');
      load();
    }
  });

  const openDetail = async c => {
    const m = UI.modal({ title: `Hợp đồng ${c.contractCode}`, size: 'modal-lg', body: '<div class="text-center py-4"><span class="spinner-border"></span></div>' });
    try {
      const d = await Http.get(`/api/contracts/${c.id}`);
      const x = d.contract;
      m.setBody(`
        <div class="row g-3 mb-3">
          <div class="col-md-6"><div class="small text-muted">Sinh viên</div><div class="fw-semibold">${UI.esc(x.studentName)} (${UI.esc(x.studentCode)})</div></div>
          <div class="col-md-3"><div class="small text-muted">Phòng hiện tại</div><div class="fw-semibold">${UI.esc(x.roomCode || '—')}</div></div>
          <div class="col-md-3"><div class="small text-muted">Trạng thái</div>${UI.badge('contract', x.status)}</div>
          <div class="col-md-3"><div class="small text-muted">Bắt đầu</div>${UI.date(x.startDate)}</div>
          <div class="col-md-3"><div class="small text-muted">Kết thúc</div>${UI.date(x.endDate)}</div>
          <div class="col-md-3"><div class="small text-muted">Tiền phòng/tháng</div>${UI.money(x.monthlyFee)}</div>
          <div class="col-md-3"><div class="small text-muted">Ngày ký</div>${UI.datetime(x.signedAt)}</div>
          ${x.terminatedAt ? `<div class="col-12"><div class="small text-muted">Chấm dứt ngày ${UI.date(x.terminatedAt)}</div>${UI.esc(x.terminatedReason)}</div>` : ''}
        </div>
        <h6 class="fw-bold">Lịch sử hợp đồng</h6>
        <div class="table-responsive"><table class="table table-x table-sm">
          <thead><tr><th>Thời điểm</th><th>Thao tác</th><th>Trước</th><th>Sau</th><th>Ghi chú</th><th>Người thực hiện</th></tr></thead>
          <tbody>${d.history.map(h => `<tr><td class="text-nowrap">${UI.datetime(h.createdAt)}</td><td>${UI.badge('action', h.action)}</td>
            <td class="small">${UI.esc(h.oldValue || '')}</td><td class="small">${UI.esc(h.newValue || '')}</td><td class="small">${UI.esc(h.note || '')}</td>
            <td class="small">${UI.esc(h.changedBy)}</td></tr>`).join('') || UI.empty(6, 'Chưa có lịch sử')}</tbody></table></div>`);
    } catch (e) {
      m.error(e.message);
    }
  };

  const handlers = { view: openDetail, edit: openEdit, sign: openSign, extend: openExtend, terminate: openTerminate, cancel: openCancel };
  tbody.addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (b) handlers[b.dataset.act](find(b.dataset.id));
  });
  root.querySelector('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); load(); });
  root.querySelector('#fStatus').onchange = e => { state.status = e.target.value; load(); };
  root.querySelector('#fExp').onchange = e => { state.expiring = e.target.checked; load(); };
  const add = root.querySelector('#btnAdd');
  if (add) add.onclick = openCreate;
  load();
})();
