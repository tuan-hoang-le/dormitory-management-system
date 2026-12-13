(() => {
  const user = Layout.mount('contracts', 'Quản lý hợp đồng');
  if (!user) return;
  const isStaff = can('contracts.viewAll');
  // Nhân viên thao tác; kết thúc / hủy là thao tác khó đảo ngược nên nhân viên gửi đề xuất, quản trị viên duyệt.
  const canDraft = can('contracts.draft');
  const canTerminate = can('contracts.propose');
  const canCancel = can('contracts.propose');
  const proposeOnly = true;
  const root = document.getElementById('content');
  const state = { q: '', status: '', expiring: false, requests: [] };
  let focusId = DeepLink.take('id');
  let focusRequest = DeepLink.take('request');
  const REQ_TYPE = { EXTEND: 'Gia hạn', TERMINATE: 'Chấm dứt / hủy' };
  const REQ_STATUS = { PENDING: ['Chờ nhân viên xử lý', 'warning'], FORWARDED: ['Chờ quản trị viên duyệt', 'info'], APPROVED: ['Đã chấp nhận', 'success'], REJECTED: ['Từ chối', 'danger'], WITHDRAWN: ['Đã rút', 'secondary'] };

  root.innerHTML = `
    <div class="alert alert-warning d-none" id="expAlert"></div>
    <div class="card-x">
      ${isStaff ? `<div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
        <div class="d-flex flex-wrap gap-2">
          <div class="input-group" style="max-width:300px">
            <span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" placeholder="Mã HĐ, mã SV, họ tên...">
          </div>
          <div class="form-check align-self-center ms-1">
            <input class="form-check-input" type="checkbox" id="fExp"><label class="form-check-label" for="fExp">Sắp hết hạn (≤ 30 ngày)</label>
          </div>
        </div>
        ${canDraft ? '<button class="btn btn-primary" id="btnAdd"><i class="bi bi-plus-lg me-1"></i>Tạo hợp đồng</button>' : ''}
      </div>` : '<div class="small text-muted mb-3"><i class="bi bi-info-circle me-1"></i>Cần ở tiếp hoặc muốn trả phòng sớm? Bấm <b>Xin gia hạn</b> hoặc <b>Xin chấm dứt</b> ở hợp đồng; nhân viên phụ trách tòa sẽ xử lý, chấm dứt hợp đồng cần quản trị viên duyệt.</div>'}
      ${isStaff ? '<div class="d-flex flex-wrap gap-2 mb-3" id="sTabs"></div>' : ''}
      <div class="table-responsive il-scroll" id="scroller"><table class="table table-x">
        <thead><tr><th>Mã HĐ</th>${isStaff ? '<th>Sinh viên</th>' : ''}<th>Phòng</th><th>Thời hạn</th><th class="text-end">Tiền phòng/tháng</th><th>Còn lại</th><th>Trạng thái</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="tbody"></tbody></table></div>
      <div class="d-flex flex-wrap justify-content-between align-items-center mt-3 gap-2">
        <div class="text-muted small" id="count"></div>
        <nav><ul class="pagination pagination-sm mb-0" id="pager"></ul></nav>
      </div>
    </div>
    <div class="card-x mt-3">
      <h6 class="fw-bold mb-3"><i class="bi bi-arrow-repeat me-1"></i>${isStaff ? 'Yêu cầu gia hạn / chấm dứt từ sinh viên' : 'Yêu cầu của tôi'}</h6>
      <div class="table-responsive" style="max-height:420px;overflow:auto"><table class="table table-x align-middle">
        <thead><tr><th>Ngày gửi</th><th>Hợp đồng</th>${isStaff ? '<th>Sinh viên</th>' : ''}<th>Loại</th><th>Ngày mong muốn</th><th>Lý do</th><th>Trạng thái</th><th>Xử lý</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="reqBody"></tbody></table></div>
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
    if (c.status === 'ACTIVE' && c.terminatedAt) return html; // đã duyệt kết thúc, chờ đến ngày chốt
    if (!isStaff) {
      const open = state.requests.some(r => r.contractId === c.id && (r.status === 'PENDING' || r.status === 'FORWARDED'));
      if (open) return html + '<span class="small text-muted ms-1">Đang chờ xử lý yêu cầu</span>';
      if (c.status === 'ACTIVE') html += `<button class="btn btn-sm btn-outline-success ms-1" data-act="reqExtend" data-id="${c.id}"><i class="bi bi-calendar-plus me-1"></i>Xin gia hạn</button>`;
      if (c.status === 'ACTIVE' || c.status === 'DRAFT') html += `<button class="btn btn-sm btn-outline-danger ms-1" data-act="reqTerminate" data-id="${c.id}"><i class="bi bi-x-octagon me-1"></i>${c.status === 'DRAFT' ? 'Xin hủy' : 'Xin chấm dứt'}</button>`;
      return html;
    }
    if ((c.status === 'DRAFT' && canDraft) || (c.status === 'ACTIVE' && can('contracts.editActiveFee'))) html += b('edit', 'bi-pencil-square', c.status === 'ACTIVE' ? 'Điều chỉnh tiền phòng' : 'Chỉnh sửa');
    if (c.status === 'DRAFT' && !c.signedAt && canDraft) html += b('sign', 'bi-pen', 'Xác nhận ký', 'text-success');
    if (c.status === 'ACTIVE' && canDraft) html += b('extend', 'bi-calendar-plus', 'Gia hạn', 'text-success');
    if (c.status === 'ACTIVE' && canTerminate) html += b('terminate', proposeOnly ? 'bi-send' : 'bi-x-octagon', proposeOnly ? 'Đề xuất kết thúc hợp đồng' : 'Kết thúc hợp đồng', 'text-danger');
    if (c.status === 'DRAFT' && canCancel) html += b('cancel', proposeOnly ? 'bi-send' : 'bi-trash', proposeOnly ? 'Đề xuất hủy bản nháp' : 'Hủy bản nháp', 'text-danger');
    return html;
  };

  const cols = isStaff ? 8 : 7;
  const rowHtml = c => `<tr data-row-id="${c.id}" class="il-row-enter">
        <td class="fw-semibold">${UI.esc(c.contractCode)}</td>
        ${isStaff ? `<td>${UI.esc(c.studentName)}<div class="small text-muted">${UI.esc(c.studentCode)}</div></td>` : ''}
        <td>${UI.esc(c.roomCode || '—')}</td>
        <td class="text-nowrap">${UI.date(c.startDate)} → ${UI.date(c.endDate)}</td>
        <td class="text-end">${UI.money(c.monthlyFee)}</td>
        <td>${remaining(c)}</td>
        <td>${UI.badge('contract', c.status)}${c.status === 'DRAFT' && c.signedAt ? '<div class="small text-muted">Đã ký, chờ hiệu lực</div>' : ''}${c.status === 'ACTIVE' && c.terminatedAt ? `<div class="small text-danger">Kết thúc ngày ${UI.date(c.terminatedAt)}</div>` : ''}${c.needsFollowUp ? '<div class="small text-danger">Vẫn đang ở phòng, cần lập HĐ mới hoặc trả phòng</div>' : ''}</td>
        <td class="text-end text-nowrap">${actions(c)}</td></tr>`;

  const renderSummary = sum => {
    const tabs = root.querySelector('#sTabs');
    if (tabs) tabs.innerHTML = UI.statusTabs('contract', state.status, sum.byStatus, sum.all);
    if (!isStaff || state.q || state.expiring || state.status) return;
    const alert = root.querySelector('#expAlert');
    const exp = sum.expiringSoon || 0, follow = sum.needsFollowUp || 0;
    alert.classList.toggle('d-none', !exp && !follow);
    alert.innerHTML = [
      exp ? `<div><i class="bi bi-alarm me-2"></i>Có <b>${exp}</b> hợp đồng sắp hết hạn trong 30 ngày. <a href="#" data-flt="exp">Xem danh sách</a></div>` : '',
      follow ? `<div class="mt-1"><i class="bi bi-exclamation-octagon me-2"></i>Có <b>${follow}</b> hợp đồng đã hết hạn nhưng sinh viên vẫn đang ở phòng. <a href="#" data-flt="follow">Xem danh sách</a></div>` : ''
    ].join('');
  };

  const paged = PagedList.create({
    scroller: root.querySelector('#scroller'), body: tbody, pager: root.querySelector('#pager'), count: root.querySelector('#count'),
    cols, size: 100, rowHeight: 62, unit: 'hợp đồng', emptyText: 'Không có hợp đồng phù hợp',
    row: rowHtml, skeleton: () => UI.skeletonRow(cols),
    fetch: (offset, limit) => Http.get('/api/contracts/page', { q: state.q, status: state.status, expiring: state.expiring, offset, limit }),
    onSummary: renderSummary,
    onLoad: () => { if (focusId) { const id = focusId; focusId = null; openDetail(find(id) || { id, contractCode: '' }); } }
  });

  const loadRequests = async () => {
    try { state.requests = await Http.get('/api/contract-requests'); renderRequests(); }
    catch (e) { reqBody.innerHTML = UI.errorRow(reqCols, e.message); }
  };
  // Tải lại sau thao tác: giữ trang hiện tại + cập nhật yêu cầu
  const load = async () => { await loadRequests(); paged.reload(true); };
  const find = id => paged.find(id);

  const reqBody = root.querySelector('#reqBody');
  const reqCols = isStaff ? 9 : 8;
  const renderRequests = () => {
    reqBody.innerHTML = state.requests.map(r => {
      const [label, cls] = REQ_STATUS[r.status];
      let acts = '';
      if (r.status === 'PENDING' && can('contracts.handleRequest')) acts = `<button class="btn btn-sm btn-success" data-req="approve" data-id="${r.id}"><i class="bi bi-check-lg"></i> ${r.type === 'TERMINATE' ? 'Chấp nhận & gửi QTV' : 'Chấp nhận'}</button>
        <button class="btn btn-sm btn-outline-danger ms-1" data-req="reject" data-id="${r.id}">Từ chối</button>`;
      else if (r.status === 'PENDING' && can('contracts.request')) acts = `<button class="btn btn-sm btn-light" data-req="withdraw" data-id="${r.id}"><i class="bi bi-arrow-counterclockwise text-danger"></i> Rút</button>`;
      else if (r.status === 'FORWARDED' && can('approvals.review')) acts = `<a class="btn btn-sm btn-outline-primary" href="approvals.html?id=${r.approvalId}">Duyệt đề xuất</a>`;
      return `<tr data-row-id="${r.id}">
        <td class="small text-nowrap">${UI.datetime(r.createdAt)}</td>
        <td class="fw-semibold">${UI.esc(r.contractCode)}<div class="small text-muted">Hết hạn ${UI.date(r.contractEndDate)}</div></td>
        ${isStaff ? `<td>${UI.esc(r.studentName)}<div class="small text-muted">${UI.esc(r.studentCode)}</div></td>` : ''}
        <td>${REQ_TYPE[r.type]}</td>
        <td class="text-nowrap">${r.requestedDate ? UI.date(r.requestedDate) : '—'}</td>
        <td class="small">${UI.esc(r.reason)}</td>
        <td><span class="badge text-bg-${cls}">${label}</span></td>
        <td class="small">${r.handledByName ? UI.esc(r.handledByName) + ' · ' + UI.datetime(r.handledAt) : '—'}${r.handleNote ? `<div class="text-muted">${UI.esc(r.handleNote)}</div>` : ''}</td>
        <td class="text-end text-nowrap">${acts}</td></tr>`;
    }).join('') || UI.empty(reqCols, 'Chưa có yêu cầu nào');
    if (focusRequest) { DeepLink.highlight(reqBody, focusRequest); focusRequest = null; }
  };

  const today = () => new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10);

  const openRequestExtend = c => UI.modal({
    title: `Xin gia hạn hợp đồng ${c.contractCode}`, submitText: 'Gửi yêu cầu', submitClass: 'btn-success',
    body: `<div class="row g-3">
      <div class="col-12 small text-muted">Hợp đồng hiện hết hạn ngày <b>${UI.date(c.endDate)}</b>.</div>
      ${UI.field('Gia hạn đến ngày', `<input name="requestedDate" type="date" class="form-control" min="${nextDay(c.endDate)}" required>`, 6)}
      ${UI.field('Lý do', '<textarea name="reason" class="form-control" rows="2" maxlength="1000" required></textarea>')}
    </div>`,
    onSubmit: async d => {
      await Http.post(`/api/contract-requests/contract/${c.id}`, { type: 'EXTEND', requestedDate: d.requestedDate, reason: d.reason });
      UI.toast('Đã gửi yêu cầu gia hạn');
      load();
    }
  });

  const openRequestTerminate = c => UI.modal({
    title: `${c.status === 'DRAFT' ? 'Xin hủy' : 'Xin chấm dứt'} hợp đồng ${c.contractCode}`, submitText: 'Gửi yêu cầu', submitClass: 'btn-danger',
    body: `<div class="row g-3">
      ${c.status === 'DRAFT' ? '' : UI.field('Ngày muốn trả phòng', `<input name="requestedDate" type="date" class="form-control" min="${c.startDate}" max="${c.endDate}">`, 6)}
      ${UI.field('Lý do', '<textarea name="reason" class="form-control" rows="2" maxlength="1000" required></textarea>')}
      <div class="col-12 small text-muted">Bạn cần thanh toán hết công nợ trước khi hợp đồng được chấm dứt. Yêu cầu do nhân viên xác nhận và quản trị viên duyệt.</div>
    </div>`,
    onSubmit: async d => {
      await Http.post(`/api/contract-requests/contract/${c.id}`, { type: 'TERMINATE', requestedDate: d.requestedDate || null, reason: d.reason });
      UI.toast('Đã gửi yêu cầu');
      load();
    }
  });

  const handleRequest = (r, kind) => {
    const extend = r.type === 'EXTEND';
    const draft = r.contractStatus === 'DRAFT';
    const dateField = kind !== 'approve' || (!extend && draft) ? ''
      : extend ? UI.field('Gia hạn đến ngày', `<input name="date" type="date" class="form-control" value="${r.requestedDate || ''}" min="${nextDay(r.contractEndDate)}" required>`, 6)
        : UI.field('Ngày trả phòng', `<input name="date" type="date" class="form-control" value="${r.requestedDate || today()}" max="${r.contractEndDate || ''}" required>`, 6, 'Ngày trong tương lai: hợp đồng rút ngắn đến ngày đó và tự kết thúc khi tới ngày');
    const forward = kind === 'approve' && !extend;
    UI.modal({
      title: kind === 'approve' ? `Chấp nhận yêu cầu ${REQ_TYPE[r.type].toLowerCase()} – ${r.contractCode}` : `Từ chối yêu cầu – ${r.contractCode}`,
      submitText: kind === 'approve' ? (forward ? 'Chấp nhận & gửi quản trị viên' : 'Chấp nhận') : 'Từ chối',
      submitClass: kind === 'approve' ? 'btn-success' : 'btn-danger',
      body: `<div class="row g-3">
        <div class="col-12 small">${UI.esc(r.studentName)} (${UI.esc(r.studentCode)}): <i>${UI.esc(r.reason)}</i></div>
        ${dateField}
        ${UI.field(kind === 'approve' ? 'Ghi chú (không bắt buộc)' : 'Lý do từ chối', `<textarea name="note" class="form-control" rows="2" ${kind === 'reject' ? 'required' : ''}></textarea>`)}
        ${forward ? '<div class="col-12 small text-muted">Chấm dứt / hủy hợp đồng là thao tác khó đảo ngược: hệ thống tạo đề xuất để quản trị viên duyệt, sinh viên được báo ở từng bước.</div>' : ''}
      </div>`,
      onSubmit: async d => {
        await Http.post(`/api/contract-requests/${r.id}/${kind}`, { date: d.date || null, note: d.note || null });
        UI.toast(kind === 'reject' ? 'Đã từ chối yêu cầu' : forward ? 'Đã chuyển quản trị viên duyệt' : 'Đã xử lý yêu cầu');
        load();
      }
    });
  };

  reqBody.addEventListener('click', async e => {
    const b = e.target.closest('[data-req]');
    if (!b) return;
    const r = state.requests.find(x => x.id == b.dataset.id);
    if (b.dataset.req === 'withdraw') {
      try { await Http.post(`/api/contract-requests/${r.id}/withdraw`); UI.toast('Đã rút yêu cầu'); load(); } catch (ex) { UI.toast(ex.message, 'error'); }
    } else handleRequest(r, b.dataset.req);
  });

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
        ${UI.field('Tiền phòng hằng tháng (₫)', '<input name="monthlyFee" type="number" min="0" step="1000" class="form-control" placeholder="Để trống = giá theo loại phòng">', 6, 'Mặc định lấy từ bảng giá theo loại phòng')}
        ${UI.field('Ngày bắt đầu', `<input name="startDate" type="date" class="form-control" value="${UI.today()}" required>`, 6)}
        ${UI.field('Ngày kết thúc', '<input name="endDate" type="date" class="form-control" required>', 6)}
      </div>`,
      onSubmit: async d => {
        if (d.endDate < d.startDate) throw new Error('Ngày kết thúc phải lớn hơn hoặc bằng ngày bắt đầu');
        const c = await Http.post('/api/contracts', { ...d, studentId: Number(d.studentId), monthlyFee: d.monthlyFee === '' ? null : Number(d.monthlyFee), contractCode: d.contractCode || null });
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
      ${UI.field('Ngày trả phòng', `<input name="terminatedDate" type="date" class="form-control" value="${UI.today()}" min="${c.startDate}" max="${c.endDate}" required>`, 6, 'Có thể chọn ngày sắp tới: hợp đồng tự kết thúc khi tới ngày')}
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
          ${x.terminatedAt ? `<div class="col-12"><div class="small text-muted">${x.status === 'ACTIVE' ? 'Đã duyệt kết thúc, hiệu lực ngày' : 'Chấm dứt ngày'} ${UI.date(x.terminatedAt)}</div>${UI.esc(x.terminatedReason)}</div>` : ''}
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

  const handlers = { view: openDetail, edit: openEdit, sign: openSign, extend: openExtend, terminate: openTerminate, cancel: openCancel, reqExtend: openRequestExtend, reqTerminate: openRequestTerminate };
  tbody.addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (b) handlers[b.dataset.act](find(b.dataset.id));
  });
  if (isStaff) {
    root.querySelector('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); paged.reload(); }, 350);
    root.querySelector('#fExp').onchange = e => { state.expiring = e.target.checked; paged.reload(); };
    root.querySelector('#sTabs').onclick = e => { const b = e.target.closest('[data-st]'); if (b) { state.status = b.dataset.st; paged.reload(); } };
    root.querySelector('#expAlert').onclick = e => {
      const a = e.target.closest('[data-flt]');
      if (!a) return;
      e.preventDefault();
      if (a.dataset.flt === 'exp') { state.expiring = true; root.querySelector('#fExp').checked = true; state.status = ''; }
      else { state.expiring = false; root.querySelector('#fExp').checked = false; state.status = 'EXPIRED'; }
      paged.reload();
    };
  }
  const add = root.querySelector('#btnAdd');
  if (add) add.onclick = openCreate;
  load();
})();
