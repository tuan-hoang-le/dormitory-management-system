(() => {
  const user = Layout.mount('payments', 'Quản lý thu phí');
  if (!user) return;
  const isStaff = user.role !== 'student';       // xem hóa đơn của mọi sinh viên
  const canOperate = can('billing.operate');      // nhân viên: lập hóa đơn, thu tiền, ghi chỉ số
  const canCancelDirect = false;                  // hủy hóa đơn luôn qua đề xuất – duyệt
  const canProposeCancel = can('invoices.propose');
  const root = document.getElementById('content');
  const state = { status: '', period: '', q: '', overdue: false, pq: '', readingPeriod: UI.currentPeriod() };

  root.innerHTML = `
    <div class="row g-3 mb-3" id="summary"></div>
    <ul class="nav nav-pills mb-3 gap-2">
      <li class="nav-item"><button class="nav-link active" data-tab="invoices"><i class="bi bi-receipt me-1"></i>Hóa đơn</button></li>
      ${isStaff ? '<li class="nav-item"><button class="nav-link" data-tab="readings"><i class="bi bi-speedometer2 me-1"></i>Chỉ số điện nước</button></li>' : ''}
      <li class="nav-item"><button class="nav-link" data-tab="payments"><i class="bi bi-clock-history me-1"></i>Lịch sử thanh toán</button></li>
    </ul>
    <div data-pane="invoices">
      <div class="card-x">
        <div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
          <div class="d-flex flex-wrap gap-2">
            ${isStaff ? `<div class="input-group" style="max-width:260px"><span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
              <input id="fQ" class="form-control" placeholder="Mã hóa đơn, mã HĐ, mã SV, họ tên..."></div>` : ''}
            <input id="fPeriod" type="month" class="form-control" style="width:auto" title="Kỳ thanh toán">
            <div class="form-check align-self-center ms-1"><input class="form-check-input" type="checkbox" id="fOverdue"><label class="form-check-label" for="fOverdue">Quá hạn</label></div>
          </div>
          ${canOperate ? `<div class="d-flex gap-2">
            <button class="btn btn-outline-primary" id="btnFee"><i class="bi bi-plus-circle me-1"></i>Thêm phí khác</button>
            <button class="btn btn-primary" id="btnGen"><i class="bi bi-lightning-charge me-1"></i>Lập hóa đơn kỳ</button></div>` : ''}
        </div>
        <div class="d-flex flex-wrap gap-2 mb-3" id="sTabs"></div>
        <div class="table-responsive il-scroll" id="invScroll"><table class="table table-x">
          <thead><tr><th>Mã hóa đơn</th>${isStaff ? '<th>Sinh viên</th>' : ''}<th>Kỳ</th><th class="text-end">Tổng tiền</th><th class="text-end">Đã trả</th><th class="text-end">Còn nợ</th><th>Hạn</th><th>Trạng thái</th><th class="text-end">Thao tác</th></tr></thead>
          <tbody id="invBody"></tbody></table></div>
        <div class="d-flex flex-wrap justify-content-between align-items-center mt-3 gap-2">
          <div class="text-muted small" id="invCount"></div>
          <nav><ul class="pagination pagination-sm mb-0" id="invPager"></ul></nav>
        </div>
      </div>
    </div>
    <div data-pane="readings" class="d-none">
      <div class="card-x">
        <div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
          <div class="d-flex gap-2 align-items-center"><label class="small fw-semibold">Kỳ</label><input id="rPeriod" type="month" class="form-control" style="width:auto" value="${state.readingPeriod}"></div>
          ${canOperate ? '<button class="btn btn-primary" id="btnReading"><i class="bi bi-plus-lg me-1"></i>Ghi chỉ số</button>'
            : can('billing.editReading') ? '<button class="btn btn-outline-primary" id="btnReading"><i class="bi bi-pencil-square me-1"></i>Điều chỉnh chỉ số đã nhập</button>' : ''}
        </div>
        <div class="table-responsive"><table class="table table-x">
          <thead><tr><th>Phòng</th><th>Loại</th><th class="text-end">Chỉ số cũ</th><th class="text-end">Chỉ số mới</th><th class="text-end">Tiêu thụ</th><th class="text-end">Đơn giá</th><th class="text-end">Thành tiền</th><th>Ghi lúc</th></tr></thead>
          <tbody id="rBody"></tbody></table></div>
        <div class="form-text">Tiêu thụ = Chỉ số mới - Chỉ số cũ. Tiền điện, nước của phòng được chia cho sinh viên theo số ngày ở thực tế trong kỳ khi lập hóa đơn.</div>
      </div>
    </div>
    <div data-pane="payments" class="d-none">
      <div class="card-x">
        ${isStaff ? `<div class="input-group mb-3" style="max-width:320px"><span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
          <input id="pQ" class="form-control" placeholder="Mã hóa đơn, họ tên, mã giao dịch..." autocomplete="off"></div>` : ''}
        <div class="table-responsive il-scroll" id="pScroll"><table class="table table-x">
        <thead><tr><th>Thời điểm</th><th>Hóa đơn</th>${isStaff ? '<th>Sinh viên</th>' : ''}<th class="text-end">Số tiền</th><th>Phương thức</th><th>Mã giao dịch</th><th>Người ghi nhận</th></tr></thead>
        <tbody id="pBody"></tbody></table></div>
        <div class="d-flex flex-wrap justify-content-between align-items-center mt-3 gap-2">
          <div class="text-muted small" id="pCount"></div>
          <nav><ul class="pagination pagination-sm mb-0" id="pPager"></ul></nav>
        </div></div>
    </div>`;

  const $ = s => root.querySelector(s);
  const invCols = isStaff ? 9 : 8;

  const renderSummary = sum => {
    const by = sum.byStatus || {};
    $('#summary').innerHTML = `
      <div class="col-md-4">${UI.stat('bi-receipt', 'g1', Number((sum.all || 0) - (by.CANCELLED || 0)).toLocaleString('vi-VN'), isStaff ? 'Hóa đơn (theo bộ lọc)' : 'Hóa đơn của bạn')}</div>
      <div class="col-md-4">${UI.stat('bi-cash-stack', 'g2', UI.money(sum.paid || 0), 'Đã thanh toán', 'fs-5')}</div>
      <div class="col-md-4">${UI.stat('bi-exclamation-circle-fill', 'g4', UI.money(sum.debt || 0), `Còn nợ${sum.overdue ? ` · ${sum.overdue} hóa đơn quá hạn` : ''}`, 'fs-5')}</div>`;
    $('#sTabs').innerHTML = UI.statusTabs('invoice', state.status, by, sum.all, isStaff && sum.claimed ? [] : []);
  };

  const invActions = i => {
    let html = `<button class="btn btn-sm btn-light" data-act="view" data-id="${i.id}" title="Chi tiết"><i class="bi bi-eye text-primary"></i></button>`;
    const payable = i.status !== 'CANCELLED' && Number(i.remainingAmount) > 0;
    if (payable && can('invoices.payQr')) html += `<button class="btn btn-sm btn-light ms-1" data-act="qr" data-id="${i.id}" title="Mã VietQR chuyển khoản"><i class="bi bi-qr-code text-primary"></i></button>`;
    if (!isStaff) return html;
    if (payable && canOperate) html += `<button class="btn btn-sm btn-success ms-1" data-act="pay" data-id="${i.id}">Thu tiền</button>`;
    if ((canCancelDirect || canProposeCancel) && i.status === 'UNPAID' && Number(i.paidAmount) === 0)
      html += `<button class="btn btn-sm btn-light ms-1" data-act="cancel" data-id="${i.id}" title="${canCancelDirect ? 'Hủy hóa đơn' : 'Đề xuất hủy hóa đơn'}"><i class="bi ${canCancelDirect ? 'bi-x-circle' : 'bi-send'} text-danger"></i></button>`;
    return html;
  };

  const invRow = i => `<tr data-row-id="${i.id}" class="il-row-enter ${i.overdue ? 'table-danger' : ''}">
          <td class="fw-semibold">${UI.esc(i.invoiceCode)}</td>
          ${isStaff ? `<td>${UI.esc(i.studentName)}<div class="small text-muted">${UI.esc(i.studentCode)}</div></td>` : ''}
          <td>${UI.period(i.billingPeriod)}</td>
          <td class="text-end fw-semibold">${UI.money(i.totalAmount)}</td>
          <td class="text-end">${UI.money(i.paidAmount)}</td>
          <td class="text-end ${Number(i.remainingAmount) > 0 ? 'text-danger fw-semibold' : ''}">${UI.money(i.remainingAmount)}</td>
          <td class="text-nowrap">${UI.date(i.dueDate)}</td>
          <td>${UI.badge('invoice', i.status)}${i.overdue ? ' <span class="badge-s b-red">Quá hạn</span>' : ''}${i.transferClaimedAt && i.remainingAmount > 0 ? '<div><span class="badge text-bg-warning mt-1"><i class="bi bi-hourglass-split"></i> Chờ xác nhận CK</span></div>' : ''}</td>
          <td class="text-end text-nowrap">${invActions(i)}</td></tr>`;
  const invPaged = PagedList.create({
    scroller: $('#invScroll'), body: $('#invBody'), pager: $('#invPager'), count: $('#invCount'),
    cols: invCols, size: 100, rowHeight: 58, unit: 'hóa đơn', emptyText: 'Không có hóa đơn phù hợp',
    row: invRow, skeleton: () => UI.skeletonRow(invCols),
    fetch: (offset, limit) => Http.get('/api/invoices/page', { status: state.status, period: state.period, q: state.q, overdue: state.overdue, offset, limit }),
    onSummary: renderSummary
  });
  // Sau thao tác: giữ trang đang xem
  const loadInvoices = () => invPaged.reload(true);

  const detailBody = d => {
    const i = d.invoice;
    const editable = (canOperate || can('invoices.removeItem')) && i.status === 'UNPAID' && d.payments.length === 0;
    return `
      <div class="row g-3 mb-3">
        <div class="col-md-5"><div class="small text-muted">Sinh viên</div><div class="fw-semibold">${UI.esc(i.studentName)} (${UI.esc(i.studentCode)})</div></div>
        <div class="col-md-3"><div class="small text-muted">Hợp đồng</div>${UI.esc(d.contractCode)}</div>
        <div class="col-md-2"><div class="small text-muted">Kỳ</div>${UI.period(i.billingPeriod)}</div>
        <div class="col-md-2"><div class="small text-muted">Hạn</div>${UI.date(i.dueDate)}</div>
      </div>
      <table class="table table-x table-sm">
        <thead><tr><th>Khoản phí</th><th>Diễn giải</th><th class="text-end">SL</th><th class="text-end">Đơn giá</th><th class="text-end">Thành tiền</th>${editable ? '<th></th>' : ''}</tr></thead>
        <tbody>${d.items.map(it => `<tr><td>${UI.badge('fee', it.feeType)}</td><td class="small">${UI.esc(it.description)}</td>
          <td class="text-end">${UI.num(it.quantity)}</td><td class="text-end">${UI.money(it.unitPrice)}</td><td class="text-end">${UI.money(it.amount)}</td>
          ${editable ? `<td class="text-end">${it.feeType === 'OTHER' && can('invoices.removeItem') ? `<button type="button" class="btn btn-sm btn-light" data-del-item="${it.id}"><i class="bi bi-trash text-danger"></i></button>` : ''}</td>` : ''}</tr>`).join('')}</tbody>
        <tfoot>
          <tr><th colspan="4" class="text-end">Tổng cộng</th><th class="text-end">${UI.money(i.totalAmount)}</th>${editable ? '<th></th>' : ''}</tr>
          <tr><td colspan="4" class="text-end">Đã thanh toán</td><td class="text-end">${UI.money(i.paidAmount)}</td>${editable ? '<td></td>' : ''}</tr>
          <tr><th colspan="4" class="text-end">Còn nợ</th><th class="text-end text-danger">${UI.money(i.remainingAmount)}</th>${editable ? '<th></th>' : ''}</tr>
        </tfoot>
      </table>
      ${editable && canOperate ? `<div class="row g-2 align-items-end mb-3" id="addItemRow">
        <div class="col-md-6"><label class="form-label small fw-semibold">Thêm khoản phí khác</label><input class="form-control" id="itemDesc" placeholder="VD: Phí gửi xe" maxlength="255"></div>
        <div class="col-md-4"><input class="form-control" id="itemAmount" type="number" min="1" step="1000" placeholder="Số tiền"></div>
        <div class="col-md-2"><button type="button" class="btn btn-outline-primary w-100" id="itemAdd">Thêm</button></div></div>` : ''}
      <h6 class="fw-bold">Lịch sử thanh toán</h6>
      <table class="table table-x table-sm"><thead><tr><th>Thời điểm</th><th class="text-end">Số tiền</th><th>Phương thức</th><th>Mã giao dịch</th><th>Người ghi nhận</th></tr></thead>
        <tbody>${d.payments.map(p => `<tr><td>${UI.datetime(p.paidAt)}</td><td class="text-end">${UI.money(p.amount)}</td><td>${UI.label('method', p.paymentMethod)}</td>
          <td>${UI.esc(p.transactionCode || '—')}</td><td>${UI.esc(p.recordedBy || '')}</td></tr>`).join('') || UI.empty(5, 'Chưa có thanh toán')}</tbody></table>`;
  };

  const openDetail = async id => {
    const m = UI.modal({ title: 'Chi tiết hóa đơn', size: 'modal-xl', body: '<div class="text-center py-4"><span class="spinner-border"></span></div>' });
    const show = d => {
      m.el.querySelector('.modal-title').textContent = `Hóa đơn ${d.invoice.invoiceCode}`;
      m.setBody(detailBody(d));
      const add = m.el.querySelector('#itemAdd');
      if (add) add.onclick = async () => {
        try {
          const desc = m.el.querySelector('#itemDesc').value.trim();
          const amount = Number(m.el.querySelector('#itemAmount').value);
          if (!desc || !(amount > 0)) throw new Error('Nhập tên khoản phí và số tiền lớn hơn 0');
          show(await Http.post(`/api/invoices/${id}/items`, { description: desc, amount }));
          loadInvoices();
        } catch (e) { m.error(e.message); }
      };
      m.el.querySelectorAll('[data-del-item]').forEach(b => b.onclick = async () => {
        try { show(await Http.del(`/api/invoices/${id}/items/${b.dataset.delItem}`)); loadInvoices(); }
        catch (e) { m.error(e.message); }
      });
    };
    try { show(await Http.get(`/api/invoices/${id}`)); } catch (e) { m.error(e.message); }
  };

  const openPay = i => UI.modal({
    title: `Thu tiền hóa đơn ${i.invoiceCode}`, submitText: 'Ghi nhận thanh toán', submitClass: 'btn-success',
    body: `<div class="row g-3">
      <div class="col-12 small text-muted">${UI.esc(i.studentName)} · Kỳ ${UI.period(i.billingPeriod)} · Tổng ${UI.money(i.totalAmount)} · Còn nợ <b class="text-danger">${UI.money(i.remainingAmount)}</b></div>
      ${UI.field('Số tiền (₫)', `<input name="amount" type="number" min="1" max="${Number(i.remainingAmount)}" class="form-control" value="${Number(i.remainingAmount)}" required>`, 6, 'Không được vượt quá số tiền còn nợ')}
      ${UI.field('Phương thức', `<select name="paymentMethod" class="form-select">${UI.options('method', 'CASH')}</select>`, 6)}
      ${UI.field('Mã giao dịch', '<input name="transactionCode" class="form-control" maxlength="100" placeholder="Bắt buộc nếu chuyển khoản">', 6)}
      ${UI.field('Thời điểm thanh toán', '<input name="paidAt" type="datetime-local" class="form-control">', 6, 'Để trống = thời điểm hiện tại')}
    </div>`,
    onSubmit: async d => {
      if (d.paymentMethod === 'BANK_TRANSFER' && !d.transactionCode.trim()) throw new Error('Vui lòng nhập mã giao dịch chuyển khoản');
      const r = await Http.post(`/api/invoices/${i.id}/payments`, {
        amount: Number(d.amount), paymentMethod: d.paymentMethod,
        transactionCode: d.transactionCode.trim() || null, paidAt: d.paidAt ? `${d.paidAt}:00` : null
      });
      UI.toast(`Đã ghi nhận. Trạng thái: ${UI.label('invoice', r.invoice.status)}`);
      loadInvoices();
    }
  });

  const openCancel = i => canCancelDirect ? UI.modal({
    title: `Hủy hóa đơn ${i.invoiceCode}`, submitText: 'Hủy hóa đơn', submitClass: 'btn-danger',
    body: '<p class="mb-0">Hóa đơn bị hủy sẽ không còn yêu cầu thu phí và không được tính vào doanh thu/công nợ. Tiếp tục?</p>',
    onSubmit: async () => { await Http.post(`/api/invoices/${i.id}/cancel`); UI.toast('Đã hủy hóa đơn'); loadInvoices(); }
  }) : UI.modal({
    title: `Đề xuất hủy hóa đơn ${i.invoiceCode}`, submitText: 'Gửi đề xuất', submitClass: 'btn-danger',
    body: `<div class="alert alert-info py-2 small"><i class="bi bi-send me-1"></i>Hóa đơn chỉ bị hủy khi quản trị viên duyệt đề xuất.</div>
      ${UI.field('Lý do hủy', '<input name="reason" class="form-control" maxlength="1000" required>')}`,
    onSubmit: async d => {
      await Http.post('/api/approvals', { actionType: 'INVOICE_CANCEL', targetId: i.id, reason: d.reason });
      UI.toast('Đã gửi đề xuất, chờ quản trị viên duyệt');
    }
  });

  /** Mã VietQR: quét bằng app ngân hàng, số tiền và nội dung (mã hóa đơn) đã điền sẵn. */
  /**
   * Thanh toán VietQR. Sinh viên quét mã, chuyển khoản rồi bấm "Tôi đã thanh toán" → hóa đơn chuyển "Chờ xác nhận",
   * nhân viên phụ trách nhận thông báo. Nhân viên/quản trị viên bấm "Xác nhận đã nhận tiền" → hóa đơn "Đã thanh toán".
   */
  const openQr = async id => {
    let q, inv;
    try {
      [q, { invoice: inv }] = await Promise.all([Http.get(`/api/invoices/${id}/payment-qr`), Http.get(`/api/invoices/${id}`)]);
    } catch (e) { UI.toast(e.message, 'error'); return; }
    const claimed = inv.transferClaimedAt;
    const studentWaiting = !isStaff && claimed;
    UI.modal({
      title: `Thanh toán hóa đơn ${q.invoiceCode}`,
      submitText: isStaff ? 'Xác nhận đã nhận tiền' : 'Tôi đã thanh toán',
      submitClass: 'btn-success',
      body: `<div class="text-center">
        <img src="${UI.esc(q.imageUrl)}" alt="Mã VietQR hóa đơn ${UI.esc(q.invoiceCode)}" class="img-fluid mb-3" style="max-width:280px">
        <div class="fs-4 fw-bold text-primary">${UI.money(q.amount)}</div></div>
        <table class="table table-sm mt-3 mb-2">
          <tr><td class="text-muted">Ngân hàng</td><td class="fw-semibold">${UI.esc(q.bankName)}</td></tr>
          <tr><td class="text-muted">Số tài khoản</td><td class="fw-semibold">${UI.esc(q.accountNo)}</td></tr>
          <tr><td class="text-muted">Chủ tài khoản</td><td class="fw-semibold">${UI.esc(q.accountName)}</td></tr>
          <tr><td class="text-muted">Nội dung</td><td class="fw-semibold">${UI.esc(q.transferContent)}</td></tr>
        </table>
        ${claimed ? `<div class="alert alert-warning py-2 small mb-2"><i class="bi bi-hourglass-split me-1"></i>Sinh viên đã báo chuyển khoản lúc ${UI.datetime(claimed)}${isStaff ? '. Kiểm tra tài khoản ngân hàng rồi bấm xác nhận.' : ', đang chờ ban quản lý xác nhận.'}</div>` : ''}
        <div class="small text-muted">${isStaff
          ? `Bấm <b>Xác nhận đã nhận tiền</b> khi tài khoản đã nhận đủ ${UI.money(q.amount)} với nội dung trên: hệ thống ghi nhận thanh toán chuyển khoản và chuyển hóa đơn sang <b>Đã thanh toán</b>.`
          : 'Mở app ngân hàng → Quét QR, giữ nguyên nội dung chuyển khoản. Chuyển xong bấm <b>Tôi đã thanh toán</b>; hóa đơn chuyển sang <b>Chờ xác nhận</b> và tự chuyển <b>Đã thanh toán</b> khi ban quản lý xác nhận.'}</div>`,
      onSubmit: studentWaiting ? undefined : async () => {
        if (isStaff) {
          await Http.post(`/api/invoices/${id}/confirm-transfer`);
          UI.toast(`Đã xác nhận thanh toán hóa đơn ${q.invoiceCode}`);
        } else {
          await Http.post(`/api/invoices/${id}/claim-transfer`);
          UI.toast('Đã báo thanh toán, chờ ban quản lý xác nhận');
        }
        loadInvoices();
      }
    });
  };

  const openGenerate = () => UI.modal({
    title: 'Lập hóa đơn theo kỳ', submitText: 'Lập hóa đơn', size: 'modal-lg',
    body: `<div class="row g-3" id="genForm">
      ${UI.field('Kỳ thanh toán', `<input name="billingPeriod" type="month" class="form-control" value="${UI.currentPeriod()}" required>`, 6)}
      ${UI.field('Hạn thanh toán', '<input name="dueDate" type="date" class="form-control">', 6, 'Để trống = ngày 10 tháng sau')}
      <div class="col-12 small text-muted">Hệ thống lập hóa đơn cho mọi hợp đồng có hiệu lực trong kỳ: tiền phòng theo hợp đồng (tính theo ngày nếu nhận/trả phòng giữa kỳ) và tiền điện, nước theo chỉ số đã ghi của phòng. Hợp đồng đã có hóa đơn kỳ này sẽ được bỏ qua.</div>
    </div><div id="genResult"></div>`,
    onSubmit: async (d, m) => {
      const r = await Http.post('/api/invoices/generate', { billingPeriod: d.billingPeriod, dueDate: d.dueDate || null });
      m.el.querySelector('#genResult').innerHTML = `
        <div class="alert alert-${r.created ? 'success' : 'secondary'} mt-3 mb-2">Đã lập <b>${r.created}</b> hóa đơn cho kỳ ${UI.period(r.billingPeriod)}.</div>
        ${r.warnings.length ? `<div class="alert alert-warning py-2 small mb-2"><b>Lưu ý:</b><ul class="mb-0">${r.warnings.map(w => `<li>${UI.esc(w)}</li>`).join('')}</ul></div>` : ''}
        ${r.skipped.length ? `<div class="alert alert-light py-2 small mb-0"><b>Bỏ qua:</b><ul class="mb-0">${r.skipped.map(w => `<li>${UI.esc(w)}</li>`).join('')}</ul></div>` : ''}`;
      m.el.querySelector('[data-submit]').classList.add('d-none');
      loadInvoices();
      return true;
    }
  });

  const openOtherFee = async () => {
    let rooms = [], students = [];
    try { [rooms, students] = await Promise.all([Http.get('/api/lookups/rooms'), Http.get('/api/lookups/students')]); }
    catch (e) { UI.toast(e.message, 'error'); return; }
    UI.modal({
      title: 'Thêm khoản phí khác', submitText: 'Áp dụng', size: 'modal-lg',
      body: `<div class="row g-3">
        ${UI.field('Kỳ áp dụng', `<input name="billingPeriod" type="month" class="form-control" value="${UI.currentPeriod()}" required>`, 4)}
        ${UI.field('Tên khoản phí', '<input name="description" class="form-control" maxlength="255" placeholder="VD: Phí vệ sinh" required>', 5)}
        ${UI.field('Số tiền / sinh viên (₫)', '<input name="amount" type="number" min="1" step="1000" class="form-control" required>', 3)}
        ${UI.field('Áp dụng cho cả phòng', `<select name="roomId" class="form-select"><option value="">-- Không chọn --</option>${rooms.map(r => `<option value="${r.id}">${UI.esc(r.roomCode)} (${r.occupied} người)</option>`).join('')}</select>`, 6)}
        ${UI.field('Hoặc chọn sinh viên', `<select name="studentIds" class="form-select" multiple size="6">${students.map(s => `<option value="${s.id}">${UI.esc(s.fullName)} (${UI.esc(s.studentCode)})${s.roomCode ? ' - ' + UI.esc(s.roomCode) : ''}</option>`).join('')}</select>`, 6, 'Giữ Ctrl để chọn nhiều')}
        <div class="col-12 small text-muted">Khoản phí được thêm vào hóa đơn kỳ tương ứng của sinh viên. Hóa đơn đã ghi nhận thanh toán thì không được điều chỉnh.</div>
        <div class="col-12" id="feeResult"></div>
      </div>`,
      onSubmit: async (d, m) => {
        const ids = [...m.form.querySelector('[name=studentIds]').selectedOptions].map(o => Number(o.value));
        const r = await Http.post('/api/fees/other', {
          billingPeriod: d.billingPeriod, description: d.description, amount: Number(d.amount),
          roomId: d.roomId ? Number(d.roomId) : null, studentIds: ids
        });
        m.el.querySelector('#feeResult').innerHTML = `<div class="alert alert-${r.applied ? 'success' : 'warning'} py-2 mb-0">Đã thêm vào ${r.applied} hóa đơn.
          ${r.skipped.length ? `<ul class="mb-0 small">${r.skipped.map(s => `<li>${UI.esc(s)}</li>`).join('')}</ul>` : ''}</div>`;
        loadInvoices();
        return true;
      }
    });
  };

  const loadReadings = async () => {
    const body = $('#rBody');
    body.innerHTML = UI.loading(8);
    try {
      const rows = await Http.get('/api/utility-readings', { period: state.readingPeriod });
      body.innerHTML = rows.map(r => `<tr><td class="fw-semibold">${UI.esc(r.roomCode)}</td><td>${UI.badge('utility', r.utilityType)}</td>
        <td class="text-end">${UI.num(r.previousIndex)}</td><td class="text-end">${UI.num(r.currentIndex)}</td>
        <td class="text-end">${UI.num(r.consumption)} ${r.utilityType === 'ELECTRICITY' ? 'kWh' : 'm³'}</td>
        <td class="text-end">${UI.money(r.unitPrice)}</td><td class="text-end fw-semibold">${UI.money(r.totalAmount)}</td>
        <td class="small">${UI.datetime(r.createdAt)}</td></tr>`).join('') || UI.empty(8, 'Chưa ghi chỉ số nào trong kỳ này');
    } catch (e) {
      body.innerHTML = UI.errorRow(8, e.message);
    }
  };

  const openReading = async () => {
    let rooms = [];
    try { rooms = await Http.get('/api/lookups/rooms'); } catch (e) { UI.toast(e.message, 'error'); return; }
    UI.modal({
      title: 'Ghi chỉ số điện nước', submitText: 'Lưu chỉ số',
      body: `<div class="row g-3">
        ${UI.field('Kỳ', `<input name="billingPeriod" type="month" class="form-control" value="${state.readingPeriod}" required>`, 6)}
        ${UI.field('Loại', `<select name="utilityType" class="form-select">${UI.options('utility', 'ELECTRICITY')}</select>`, 6)}
        ${UI.field('Phòng', `<select name="roomId" class="form-select" required><option value="">-- Chọn phòng --</option>${rooms.map(r => `<option value="${r.id}">${UI.esc(r.roomCode)}</option>`).join('')}</select>`)}
        ${UI.field('Chỉ số cũ', '<input name="previousIndex" type="number" min="0" step="0.01" class="form-control">', 4, '<span id="prevHint">Chọn phòng để lấy chỉ số kỳ trước</span>')}
        ${UI.field('Chỉ số mới', '<input name="currentIndex" type="number" min="0" step="0.01" class="form-control" required>', 4)}
        ${UI.field('Đơn giá (₫)', '<input name="unitPrice" type="number" min="0" step="100" class="form-control" required>', 4)}
        <div class="col-12"><div class="small" id="calc"></div></div>
      </div>`,
      onShown: m => {
        const f = m.form;
        const refresh = async () => {
          const roomId = f.roomId.value, type = f.utilityType.value, period = f.billingPeriod.value;
          if (!roomId || !period) return;
          try {
            const p = await Http.get('/api/utility-readings/previous', { roomId, type, period });
            const prev = f.previousIndex;
            if (p.previousIndex !== null) {
              prev.value = p.previousIndex; prev.readOnly = true;
              m.el.querySelector('#prevHint').textContent = `Lấy từ kỳ ${UI.period(p.fromPeriod)}`;
              if (!f.unitPrice.value && p.lastUnitPrice !== null) f.unitPrice.value = p.lastUnitPrice;
            } else {
              prev.readOnly = false;
              m.el.querySelector('#prevHint').textContent = 'Chưa có kỳ trước, nhập chỉ số ban đầu';
            }
            calc();
          } catch (e) { m.error(e.message); }
        };
        const calc = () => {
          const used = Number(f.currentIndex.value) - Number(f.previousIndex.value);
          const el = m.el.querySelector('#calc');
          if (!f.currentIndex.value || f.previousIndex.value === '') { el.textContent = ''; return; }
          el.innerHTML = used < 0 ? '<span class="text-danger">Chỉ số mới không được nhỏ hơn chỉ số cũ</span>'
            : `Tiêu thụ <b>${UI.num(used)}</b> × ${UI.money(f.unitPrice.value)} = <b>${UI.money(used * Number(f.unitPrice.value || 0))}</b>`;
        };
        ['roomId', 'utilityType', 'billingPeriod'].forEach(n => f[n].addEventListener('change', () => { f.unitPrice.value = ''; refresh(); }));
        ['currentIndex', 'previousIndex', 'unitPrice'].forEach(n => f[n].addEventListener('input', calc));
      },
      onSubmit: async d => {
        await Http.post('/api/utility-readings', {
          roomId: Number(d.roomId), utilityType: d.utilityType, billingPeriod: d.billingPeriod,
          previousIndex: d.previousIndex === '' ? null : Number(d.previousIndex),
          currentIndex: Number(d.currentIndex), unitPrice: Number(d.unitPrice)
        });
        UI.toast('Đã lưu chỉ số');
        state.readingPeriod = d.billingPeriod;
        $('#rPeriod').value = d.billingPeriod;
        loadReadings();
      }
    });
  };

  const pCols = isStaff ? 7 : 6;
  const payPaged = PagedList.create({
    scroller: $('#pScroll'), body: $('#pBody'), pager: $('#pPager'), count: $('#pCount'),
    cols: pCols, size: 100, rowHeight: 50, unit: 'lần thanh toán', emptyText: 'Chưa có thanh toán',
    skeleton: () => UI.skeletonRow(pCols),
    row: p => `<tr class="il-row-enter"><td>${UI.datetime(p.paidAt)}</td><td>${UI.esc(p.invoiceCode)}</td>
        ${isStaff ? `<td>${UI.esc(p.studentName)}</td>` : ''}<td class="text-end fw-semibold">${UI.money(p.amount)}</td>
        <td>${UI.label('method', p.paymentMethod)}</td><td>${UI.esc(p.transactionCode || '—')}</td><td>${UI.esc(p.recordedBy || '')}</td></tr>`,
    fetch: (offset, limit) => Http.get('/api/payments/page', { q: state.pq, offset, limit })
  });
  const loadPayments = () => payPaged.reload();
  if ($('#pQ')) $('#pQ').oninput = UI.debounce(e => { state.pq = e.target.value.trim(); payPaged.reload(); }, 350);

  root.querySelectorAll('[data-tab]').forEach(btn => btn.onclick = () => {
    root.querySelectorAll('[data-tab]').forEach(b => b.classList.toggle('active', b === btn));
    root.querySelectorAll('[data-pane]').forEach(p => p.classList.toggle('d-none', p.dataset.pane !== btn.dataset.tab));
    if (btn.dataset.tab === 'readings') loadReadings();
    if (btn.dataset.tab === 'payments') loadPayments();
  });

  const findInv = id => invPaged.find(id);
  $('#invBody').addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (!b) return;
    if (b.dataset.act === 'view') openDetail(b.dataset.id);
    if (b.dataset.act === 'pay') openPay(findInv(b.dataset.id));
    if (b.dataset.act === 'cancel') openCancel(findInv(b.dataset.id));
    if (b.dataset.act === 'qr') openQr(b.dataset.id);
  });
  const payParam = new URLSearchParams(location.search).get('pay');
  if (payParam) openQr(payParam);
  const focusId = DeepLink.take('id');
  if (focusId) openDetail(focusId);
  if ($('#fQ')) $('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); invPaged.reload(); }, 350);
  $('#fPeriod').onchange = e => { state.period = e.target.value; invPaged.reload(); };
  $('#sTabs').onclick = e => { const b = e.target.closest('[data-st]'); if (b) { state.status = b.dataset.st; invPaged.reload(); } };
  $('#fOverdue').onchange = e => { state.overdue = e.target.checked; invPaged.reload(); };
  if (canOperate) {
    $('#btnGen').onclick = openGenerate;
    $('#btnFee').onclick = openOtherFee;
  }
  if ($('#btnReading')) $('#btnReading').onclick = openReading;
  if (isStaff) {
    $('#rPeriod').onchange = e => { state.readingPeriod = e.target.value; loadReadings(); };
  }
  invPaged.reload();
})();
