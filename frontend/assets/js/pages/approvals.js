(() => {
  const user = Layout.mount('approvals', 'Đề xuất & phê duyệt');
  if (!user) return;
  const isReviewer = can('approvals.review');
  const root = document.getElementById('content');
  const ACTION = { CONTRACT_TERMINATE: 'Kết thúc hợp đồng', CONTRACT_CANCEL: 'Hủy hợp đồng nháp', INVOICE_CANCEL: 'Hủy hóa đơn', PASSWORD_RESET: 'Đặt lại mật khẩu' };
  const CATEGORY = [
    { id: '', label: 'Tất cả', icon: 'bi-grid' },
    { id: 'contract', label: 'Hợp đồng', icon: 'bi-file-earmark-text', types: ['CONTRACT_TERMINATE', 'CONTRACT_CANCEL'] },
    { id: 'invoice', label: 'Hóa đơn', icon: 'bi-cash-coin', types: ['INVOICE_CANCEL'] },
    ...(isReviewer ? [{ id: 'password', label: 'Mật khẩu', icon: 'bi-key', types: ['PASSWORD_RESET'] }] : [])
  ];
  const STATUS = { PENDING: ['Chờ duyệt', 'warning'], APPROVED: ['Đã duyệt', 'success'], REJECTED: ['Từ chối', 'danger'], FAILED: ['Lỗi', 'secondary'] };
  const INBOX = [
    { id: '', label: 'Tất cả', icon: 'bi-grid' },
    { id: 'CONTRACT', label: 'Hợp đồng', icon: 'bi-file-earmark-text' },
    { id: 'REGISTRATION', label: 'Đăng ký ở', icon: 'bi-clipboard-check' },
    { id: 'PAYMENT', label: 'Chuyển khoản', icon: 'bi-cash-coin' },
    { id: 'MAINTENANCE', label: 'Sự cố', icon: 'bi-tools' },
    { id: 'PRIORITY', label: 'Diện ưu tiên', icon: 'bi-star' }
  ];
  const TAB = isReviewer
    ? { proposals: 'Cần bạn duyệt', inbox: 'Yêu cầu sinh viên (nhân viên xử lý)' }
    : { inbox: 'Yêu cầu từ sinh viên', proposals: 'Đề xuất gửi quản trị viên' };
  const state = { tab: isReviewer ? 'proposals' : 'inbox', status: 'PENDING', category: '', rows: [], inboxCategory: '', inbox: [] };
  const inCategory = (a, c) => !c.types || c.types.includes(a.actionType);
  let focusId = DeepLink.take('id');
  if (focusId) { state.status = ''; state.tab = 'proposals'; }
  let focusPriority = DeepLink.take('priority');
  if (focusPriority) { state.tab = 'inbox'; state.inboxCategory = 'PRIORITY'; }

  root.innerHTML = `
    <ul class="nav nav-tabs mb-3" id="mainTabs"></ul>
    <div id="inboxPane">
      <div class="alert alert-light border small mb-3"><i class="bi bi-info-circle me-1"></i>${isReviewer
        ? 'Các yêu cầu sinh viên đã gửi và đang chờ nhân viên phụ trách tòa xử lý. Bạn theo dõi tại đây; riêng sự cố bạn có thể giao việc cho nhân viên.'
        : 'Sinh viên gửi yêu cầu, bạn là người xử lý. Riêng chấm dứt / hủy hợp đồng: bạn xác nhận trước, sau đó quản trị viên duyệt.'}</div>
      <div class="card-x">
        <div class="d-flex flex-wrap gap-2 mb-3" id="inboxCats"></div>
        <div class="table-responsive"><table class="table table-x">
          <thead><tr><th>Ngày gửi</th><th>Yêu cầu</th><th>Sinh viên</th><th>Nội dung</th><th class="text-end">Thao tác</th></tr></thead>
          <tbody id="inboxBody"></tbody></table></div>
      </div>
    </div>
    <div id="proposalPane">
    <div class="alert alert-light border small mb-3"><i class="bi bi-info-circle me-1"></i>${isReviewer
      ? 'Khi duyệt, hệ thống thực hiện ngay thao tác với đầy đủ kiểm tra nghiệp vụ (ví dụ sinh viên còn nợ thì không kết thúc được hợp đồng). Nếu thao tác không hợp lệ, đề xuất vẫn ở trạng thái chờ.'
      : 'Các thao tác khó đảo ngược cần quản trị viên duyệt. Gửi đề xuất từ trang Hợp đồng hoặc Thu phí; theo dõi kết quả tại đây.'}</div>
    <div class="card-x">
      <div class="d-flex flex-wrap gap-2 mb-3 align-items-center">
        <div class="d-flex flex-wrap gap-2 me-auto" id="cats"></div>
        <select id="fStatus" class="form-select" style="max-width:200px">
          <option value="">Tất cả trạng thái</option>
          ${Object.entries(STATUS).filter(([k]) => k !== 'FAILED').map(([k, v]) => `<option value="${k}" ${k === state.status ? 'selected' : ''}>${v[0]}</option>`).join('')}
        </select>
      </div>
      <div class="table-responsive"><table class="table table-x">
        <thead><tr><th>Ngày gửi</th><th>Loại</th><th>Đối tượng</th><th>Lý do</th>${isReviewer ? '<th>Người đề xuất</th>' : ''}<th>Trạng thái</th><th>Kết quả</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="tb"></tbody></table></div>
    </div>
    </div>`;
  const inboxBody = document.getElementById('inboxBody');
  const tb = document.getElementById('tb');
  const cols = isReviewer ? 8 : 7;

  const renderTabs = () => {
    const count = { inbox: state.inbox.length, proposals: state.rows.filter(a => a.status === 'PENDING').length };
    document.getElementById('mainTabs').innerHTML = Object.entries(TAB).map(([id, label]) => `<li class="nav-item">
      <a class="nav-link ${state.tab === id ? 'active fw-semibold' : ''}" href="#" data-tab="${id}">${label}${count[id] ? ` <span class="badge text-bg-warning ms-1">${count[id]}</span>` : ''}</a></li>`).join('');
    document.getElementById('inboxPane').classList.toggle('d-none', state.tab !== 'inbox');
    document.getElementById('proposalPane').classList.toggle('d-none', state.tab !== 'proposals');
  };

  const inboxActions = r => {
    const link = label => `<a class="btn btn-sm btn-outline-primary" href="${r.link}">${label}</a>`;
    if (r.category === 'PRIORITY' && isReviewer) return `<a class="btn btn-sm btn-outline-primary" href="${Priority.fileUrl(r)}" target="_blank" rel="noopener">Xem minh chứng</a>`;
    if (isReviewer) return link(r.category === 'MAINTENANCE' ? 'Giao việc' : 'Xem');
    const buttons = (yes, no) => `<button class="btn btn-sm btn-success" data-inbox="approve" data-cat="${r.category}" data-id="${r.id}"><i class="bi bi-check-lg"></i> ${yes}</button>
      <button class="btn btn-sm btn-outline-danger ms-1" data-inbox="reject" data-cat="${r.category}" data-id="${r.id}">${no}</button>`;
    if (r.category === 'CONTRACT') return buttons('Chấp nhận', 'Từ chối');
    if (r.category === 'PAYMENT') return buttons('Đã nhận tiền', 'Chưa nhận được');
    if (r.category === 'PRIORITY') return buttons('Xem & xác nhận', 'Từ chối');
    return link(r.category === 'REGISTRATION' ? 'Xếp phòng' : 'Tiếp nhận');
  };

  const renderInbox = () => {
    document.getElementById('inboxCats').innerHTML = INBOX.map(c => {
      const on = c.id === state.inboxCategory;
      const n = state.inbox.filter(r => !c.id || r.category === c.id).length;
      return `<button class="btn btn-sm ${on ? 'btn-primary' : 'btn-outline-primary'}" data-cat="${c.id}"><i class="bi ${c.icon} me-1"></i>${c.label}${n ? ` <span class="badge ${on ? 'text-bg-light' : 'text-bg-warning'} ms-1">${n}</span>` : ''}</button>`;
    }).join('');
    inboxBody.innerHTML = state.inbox.filter(r => !state.inboxCategory || r.category === state.inboxCategory).map(r => `<tr data-row-id="${r.category}-${r.id}">
      <td class="small text-nowrap">${UI.datetime(r.createdAt)}</td>
      <td class="fw-semibold text-nowrap">${UI.esc(r.title)}</td>
      <td>${UI.esc(r.studentName)}<div class="small text-muted">${UI.esc(r.studentCode)}</div></td>
      <td class="small">${UI.esc(r.detail)}${r.amount != null ? `<div class="fw-semibold">${UI.money(r.amount)}</div>` : ''}</td>
      <td class="text-end text-nowrap">${inboxActions(r)}</td></tr>`).join('') || UI.empty(5, 'Không có yêu cầu nào đang chờ');
  };

  const handleTransfer = (r, kind) => UI.modal({
    title: kind === 'approve' ? 'Xác nhận đã nhận tiền' : 'Chưa nhận được tiền',
    submitText: kind === 'approve' ? 'Xác nhận đã nhận' : 'Báo lại sinh viên',
    submitClass: kind === 'approve' ? 'btn-success' : 'btn-danger',
    body: `<p>${UI.esc(r.studentName)} (${UI.esc(r.studentCode)}) báo đã chuyển <b>${UI.money(r.amount)}</b>. ${UI.esc(r.detail)}.</p>
      ${kind === 'approve' ? '<div class="small text-muted">Chỉ xác nhận khi tài khoản ngân hàng đã nhận đủ tiền. Hóa đơn sẽ chuyển sang Đã thanh toán.</div>'
        : UI.field('Lý do', '<textarea name="note" class="form-control" rows="2" maxlength="300" required></textarea>', 12, 'Sinh viên nhận được thông báo này và có thể báo lại sau khi chuyển khoản.')}`,
    onSubmit: async d => {
      await Http.post(`/api/invoices/${r.id}/${kind === 'approve' ? 'confirm' : 'reject'}-transfer`, kind === 'approve' ? {} : { note: d.note });
      UI.toast(kind === 'approve' ? 'Đã ghi nhận thanh toán' : 'Đã báo lại sinh viên');
      load();
    }
  });

  inboxBody.onclick = async e => {
    const b = e.target.closest('[data-inbox]');
    if (!b) return;
    if (b.dataset.cat === 'PAYMENT') {
      handleTransfer(state.inbox.find(r => r.category === 'PAYMENT' && r.id == b.dataset.id), b.dataset.inbox);
      return;
    }
    try {
      if (b.dataset.cat === 'PRIORITY') {
        const p = (await Http.get('/api/priority-requests', { status: 'PENDING' })).find(x => x.id == b.dataset.id);
        if (!p) { UI.toast('Yêu cầu đã được xử lý hoặc sinh viên đã rút', 'info'); load(); return; }
        Priority.handle(p, b.dataset.inbox, load);
        return;
      }
      const r = (await Http.get('/api/contract-requests')).find(x => x.id == b.dataset.id);
      if (!r || r.status !== 'PENDING') { UI.toast('Yêu cầu đã được xử lý hoặc sinh viên đã rút', 'info'); load(); return; }
      ContractRequests.handle(r, b.dataset.inbox, load);
    } catch (ex) { UI.toast(ex.message, 'error'); }
  };
  document.getElementById('inboxCats').onclick = e => {
    const b = e.target.closest('[data-cat]');
    if (b) { state.inboxCategory = b.dataset.cat; renderInbox(); }
  };
  document.getElementById('mainTabs').onclick = e => {
    const a = e.target.closest('[data-tab]');
    if (!a) return;
    e.preventDefault();
    state.tab = a.dataset.tab;
    renderTabs();
  };

  const renderCategories = () => {
    document.getElementById('cats').innerHTML = CATEGORY.map(c => {
      const on = c.id === state.category;
      const n = state.rows.filter(a => a.status === 'PENDING' && inCategory(a, c)).length;
      return `<button class="btn btn-sm ${on ? 'btn-primary' : 'btn-outline-primary'}" data-cat="${c.id}"><i class="bi ${c.icon} me-1"></i>${c.label}${n ? ` <span class="badge ${on ? 'text-bg-light' : 'text-bg-warning'} ms-1" title="Đang chờ duyệt">${n}</span>` : ''}</button>`;
    }).join('');
  };

  const render = () => {
    renderCategories();
    const category = CATEGORY.find(c => c.id === state.category);
    const rows = state.rows.filter(a => inCategory(a, category) && (!state.status || a.status === state.status));
    tb.innerHTML = rows.map(a => {
      const [label, cls] = STATUS[a.status];
      let acts = '';
      if (a.status === 'PENDING' && isReviewer) acts = `<button class="btn btn-sm btn-success" data-act="approve" data-id="${a.id}"><i class="bi bi-check-lg"></i> Duyệt</button>
        <button class="btn btn-sm btn-outline-danger ms-1" data-act="reject" data-id="${a.id}">Từ chối</button>`;
      else if (a.status === 'PENDING' && a.requestedById === user.id) acts = `<button class="btn btn-sm btn-light" data-act="withdraw" data-id="${a.id}" title="Rút đề xuất"><i class="bi bi-arrow-counterclockwise text-danger"></i></button>`;
      return `<tr data-row-id="${a.id}">
        <td class="small text-nowrap">${UI.datetime(a.createdAt)}</td>
        <td class="text-nowrap">${UI.esc(ACTION[a.actionType])}${a.terminatedDate ? `<div class="small text-muted">Ngày kết thúc: ${UI.date(a.terminatedDate)}</div>` : ''}</td>
        <td class="fw-semibold">${UI.esc(a.targetLabel)}</td>
        <td class="small">${UI.esc(a.reason)}</td>
        ${isReviewer ? `<td class="small">${UI.esc(a.requestedByName)}</td>` : ''}
        <td><span class="badge text-bg-${cls}">${label}</span></td>
        <td class="small">${a.reviewedByName ? `${UI.esc(a.reviewedByName)} · ${UI.datetime(a.reviewedAt)}${a.reviewNote ? `<div class="text-muted">${UI.esc(a.reviewNote)}</div>` : ''}` : '—'}</td>
        <td class="text-end text-nowrap">${acts}</td></tr>`;
    }).join('') || UI.empty(cols, 'Không có mục nào trong danh mục này');
  };

  const load = async () => {
    tb.innerHTML = UI.loading(cols);
    inboxBody.innerHTML = UI.loading(5);
    try {
      [state.rows, state.inbox] = await Promise.all([Http.get('/api/approvals'), Http.get('/api/approvals/student-requests')]);
      renderTabs();
      renderInbox();
      render();
      if (focusId) { DeepLink.highlight(tb, focusId); focusId = null; }
      if (focusPriority) {
        if (!DeepLink.highlight(inboxBody, `PRIORITY-${focusPriority}`)) UI.toast('Yêu cầu đã được xử lý hoặc sinh viên đã rút', 'info');
        focusPriority = null;
      }
    }
    catch (e) { tb.innerHTML = UI.errorRow(cols, e.message); inboxBody.innerHTML = UI.errorRow(5, e.message); }
  };

  const passwordNote = a => `<div class="alert alert-warning py-2 small">Mật khẩu của <b>${UI.esc(a.targetLabel)}</b> sẽ trở về mặc định <b>123456</b> và tài khoản bị đăng xuất khỏi mọi thiết bị.
      Hãy xác nhận đúng sinh viên trước khi duyệt, sau đó nhắc sinh viên đổi mật khẩu ngay.<div class="mt-1">${UI.esc(a.reason)}</div></div>`;

  const review = (id, kind) => {
    const a = state.rows.find(x => x.id == id);
    const isPassword = a.actionType === 'PASSWORD_RESET';
    UI.modal({
      title: kind === 'approve' ? `Duyệt: ${ACTION[a.actionType]}` : `Từ chối: ${ACTION[a.actionType]}`,
      submitText: kind === 'approve' ? 'Duyệt & thực hiện' : 'Từ chối',
      submitClass: kind === 'approve' ? 'btn-success' : 'btn-danger',
      body: (isPassword && kind === 'approve' ? passwordNote(a) : '') + UI.field(kind === 'approve' ? 'Ghi chú (không bắt buộc)' : 'Lý do từ chối', `<textarea name="note" class="form-control" rows="2" ${kind === 'reject' ? 'required' : ''}></textarea>`),
      onSubmit: async d => {
        await Http.post(`/api/approvals/${id}/${kind}`, { note: d.note || null });
        UI.toast(kind === 'approve' ? (isPassword ? 'Đã đặt lại mật khẩu về 123456' : 'Đã duyệt và thực hiện') : 'Đã từ chối');
        load();
      }
    });
  };

  tb.onclick = async e => {
    const b = e.target.closest('[data-act]');
    if (!b) return;
    if (b.dataset.act === 'withdraw') {
      try { await Http.del(`/api/approvals/${b.dataset.id}`); UI.toast('Đã rút đề xuất'); load(); } catch (ex) { UI.toast(ex.message, 'error'); }
    } else review(b.dataset.id, b.dataset.act);
  };
  document.getElementById('fStatus').onchange = e => { state.status = e.target.value; render(); };
  document.getElementById('cats').onclick = e => {
    const b = e.target.closest('[data-cat]');
    if (b) { state.category = b.dataset.cat; render(); }
  };
  renderTabs();
  load();
  window.addEventListener('ktx:data-changed', load);
})();
