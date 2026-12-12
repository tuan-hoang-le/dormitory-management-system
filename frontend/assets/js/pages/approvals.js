(() => {
  const user = Layout.mount('approvals', 'Đề xuất & phê duyệt');
  if (!user) return;
  const isReviewer = can('approvals.review');
  const root = document.getElementById('content');
  const ACTION = { CONTRACT_TERMINATE: 'Kết thúc hợp đồng', CONTRACT_CANCEL: 'Hủy hợp đồng nháp', INVOICE_CANCEL: 'Hủy hóa đơn' };
  const STATUS = { PENDING: ['Chờ duyệt', 'warning'], APPROVED: ['Đã duyệt', 'success'], REJECTED: ['Từ chối', 'danger'], FAILED: ['Lỗi', 'secondary'] };
  const state = { status: 'PENDING', rows: [] };
  let focusId = DeepLink.take('id');
  if (focusId) state.status = '';

  root.innerHTML = `
    <div class="alert alert-light border small mb-3"><i class="bi bi-info-circle me-1"></i>${isReviewer
      ? 'Khi duyệt, hệ thống thực hiện ngay thao tác với đầy đủ kiểm tra nghiệp vụ (ví dụ sinh viên còn nợ thì không kết thúc được hợp đồng). Nếu thao tác không hợp lệ, đề xuất vẫn ở trạng thái chờ.'
      : 'Các thao tác khó đảo ngược cần quản trị viên duyệt. Gửi đề xuất từ trang Hợp đồng hoặc Thu phí; theo dõi kết quả tại đây.'}</div>
    <div class="card-x">
      <div class="d-flex flex-wrap gap-2 mb-3">
        <select id="fStatus" class="form-select" style="max-width:200px">
          <option value="">Tất cả trạng thái</option>
          ${Object.entries(STATUS).filter(([k]) => k !== 'FAILED').map(([k, v]) => `<option value="${k}" ${k === state.status ? 'selected' : ''}>${v[0]}</option>`).join('')}
        </select>
      </div>
      <div class="table-responsive"><table class="table align-middle">
        <thead><tr><th>Ngày gửi</th><th>Loại</th><th>Đối tượng</th><th>Lý do</th>${isReviewer ? '<th>Người đề xuất</th>' : ''}<th>Trạng thái</th><th>Kết quả</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="tb"></tbody></table></div>
    </div>`;
  const tb = document.getElementById('tb');
  const cols = isReviewer ? 8 : 7;

  const render = () => {
    tb.innerHTML = state.rows.map(a => {
      const [label, cls] = STATUS[a.status];
      let acts = '';
      if (a.status === 'PENDING' && isReviewer) acts = `<button class="btn btn-sm btn-success" data-act="approve" data-id="${a.id}"><i class="bi bi-check-lg"></i> Duyệt</button>
        <button class="btn btn-sm btn-outline-danger ms-1" data-act="reject" data-id="${a.id}">Từ chối</button>`;
      else if (a.status === 'PENDING' && a.requestedById === user.id) acts = `<button class="btn btn-sm btn-light" data-act="withdraw" data-id="${a.id}" title="Rút đề xuất"><i class="bi bi-arrow-counterclockwise text-danger"></i></button>`;
      return `<tr data-row-id="${a.id}">
        <td class="small text-nowrap">${UI.datetime(a.createdAt)}</td>
        <td>${UI.esc(ACTION[a.actionType])}${a.terminatedDate ? `<div class="small text-muted">Ngày kết thúc: ${UI.date(a.terminatedDate)}</div>` : ''}</td>
        <td class="fw-semibold">${UI.esc(a.targetLabel)}</td>
        <td class="small">${UI.esc(a.reason)}</td>
        ${isReviewer ? `<td class="small">${UI.esc(a.requestedByName)}</td>` : ''}
        <td><span class="badge text-bg-${cls}">${label}</span></td>
        <td class="small">${a.reviewedByName ? `${UI.esc(a.reviewedByName)} · ${UI.datetime(a.reviewedAt)}${a.reviewNote ? `<div class="text-muted">${UI.esc(a.reviewNote)}</div>` : ''}` : '—'}</td>
        <td class="text-end text-nowrap">${acts}</td></tr>`;
    }).join('') || UI.empty(cols, 'Không có đề xuất nào');
  };

  const load = async () => {
    tb.innerHTML = UI.loading(cols);
    try {
      state.rows = await Http.get('/api/approvals', { status: state.status });
      render();
      if (focusId) { DeepLink.highlight(tb, focusId); focusId = null; }
    }
    catch (e) { tb.innerHTML = UI.errorRow(cols, e.message); }
  };

  const review = (id, kind) => UI.modal({
    title: kind === 'approve' ? 'Duyệt đề xuất' : 'Từ chối đề xuất',
    submitText: kind === 'approve' ? 'Duyệt & thực hiện' : 'Từ chối',
    submitClass: kind === 'approve' ? 'btn-success' : 'btn-danger',
    body: UI.field(kind === 'approve' ? 'Ghi chú (không bắt buộc)' : 'Lý do từ chối', `<textarea name="note" class="form-control" rows="2" ${kind === 'reject' ? 'required' : ''}></textarea>`),
    onSubmit: async d => {
      await Http.post(`/api/approvals/${id}/${kind}`, { note: d.note || null });
      UI.toast(kind === 'approve' ? 'Đã duyệt và thực hiện' : 'Đã từ chối đề xuất');
      load();
    }
  });

  tb.onclick = async e => {
    const b = e.target.closest('[data-act]');
    if (!b) return;
    if (b.dataset.act === 'withdraw') {
      try { await Http.del(`/api/approvals/${b.dataset.id}`); UI.toast('Đã rút đề xuất'); load(); } catch (ex) { UI.toast(ex.message, 'error'); }
    } else review(b.dataset.id, b.dataset.act);
  };
  document.getElementById('fStatus').onchange = e => { state.status = e.target.value; load(); };
  load();
})();
