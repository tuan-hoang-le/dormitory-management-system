(() => {
  const user = Layout.mount('dashboard', 'Tổng quan');
  if (!user) return;
  const root = document.getElementById('content');
  root.innerHTML = '<div class="text-center text-muted py-5"><span class="spinner-border spinner-border-sm me-2"></span>Đang tải...</div>';

  const link = (href, text) => `<a href="${href}" class="small fw-semibold text-decoration-none">${text} <i class="bi bi-arrow-right"></i></a>`;

  const renderStudent = d => {
    const c = d.currentContract;
    root.innerHTML = `
      <div class="row g-3 mb-3">
        <div class="col-sm-6 col-xl-3">${UI.stat('bi-door-open-fill', 'g1', d.roomCode || 'Chưa có', 'Phòng đang ở', 'fs-5', d.building ? `<div class="small text-muted">Tòa ${UI.esc(d.building)} · từ ${UI.date(d.residentSince)}</div>` : '')}</div>
        <div class="col-sm-6 col-xl-3">${UI.stat('bi-file-earmark-text-fill', 'g2', c ? UI.date(c.endDate) : '—', 'Hợp đồng hết hạn', 'fs-5', c ? `<div class="small ${c.expiringSoon ? 'text-danger' : 'text-muted'}">${UI.esc(c.contractCode)}${c.daysRemaining != null ? ` · còn ${c.daysRemaining} ngày` : ''}</div>` : '')}</div>
        <div class="col-sm-6 col-xl-3">${UI.stat('bi-cash-coin', 'g3', UI.money(d.amountDue), 'Cần thanh toán', 'fs-5', `<div class="small ${d.overdueInvoices ? 'text-danger' : 'text-muted'}">${d.unpaidInvoices} hóa đơn${d.overdueInvoices ? ` · ${d.overdueInvoices} quá hạn` : ''}</div>`)}</div>
        <div class="col-sm-6 col-xl-3">${UI.stat('bi-tools', 'g4', d.openRequests, 'Yêu cầu đang xử lý')}</div>
      </div>
      ${!d.roomCode ? `<div class="alert alert-warning d-flex justify-content-between align-items-center">
        <span><i class="bi bi-info-circle me-2"></i>Bạn chưa được xếp phòng${d.latestRegistrationStatus ? ` — đăng ký gần nhất: <b>${UI.label('registration', d.latestRegistrationStatus)}</b>` : ''}.</span>
        ${link('registrations.html', 'Đăng ký ở')}</div>` : ''}
      <div class="row g-3">
        <div class="col-lg-7"><div class="card-x h-100">
          <div class="d-flex justify-content-between mb-2"><h6 class="fw-bold mb-0">Hóa đơn cần thanh toán</h6>${link('payments.html', 'Xem tất cả')}</div>
          <table class="table align-middle mb-0"><tbody>${d.invoicesToPay.map(i => `<tr>
            <td class="fw-semibold"><span class="inv-code">${UI.esc(i.invoiceCode)}</span><div class="small text-muted">Kỳ ${UI.period(i.billingPeriod)} · hạn ${UI.date(i.dueDate)}</div></td>
            <td class="text-end fw-semibold ${i.overdue ? 'text-danger' : ''}">${UI.money(i.remainingAmount)}</td>
            <td class="text-end"><a class="btn btn-sm btn-primary" href="payments.html?pay=${i.id}"><i class="bi bi-qr-code me-1"></i>Trả bằng QR</a></td></tr>`).join('')
            || '<tr><td class="text-muted text-center py-3">Bạn không còn khoản nào cần thanh toán 🎉</td></tr>'}</tbody></table>
        </div></div>
        <div class="col-lg-5"><div class="card-x h-100">
          <div class="d-flex justify-content-between mb-2"><h6 class="fw-bold mb-0">Yêu cầu sửa chữa gần đây</h6>${link('requests.html', 'Gửi yêu cầu')}</div>
          <ul class="list-unstyled mb-0">${d.recentRequests.map(r => `<li class="d-flex justify-content-between py-2 border-bottom">
            <span>${UI.esc(r.title)}<div class="small text-muted">${UI.esc(r.requestCode)} · ${UI.date(r.createdAt)}</div></span>${UI.badge('request', r.status)}</li>`).join('')
            || '<li class="text-muted small py-2">Chưa có yêu cầu nào</li>'}</ul>
        </div></div>
      </div>`;
  };

  /** Quản trị viên giám sát: gom các việc chỉ quản trị viên làm được, mỗi việc dẫn thẳng tới chức năng. */
  const loadAdminTasks = async d => {
    const box = document.getElementById('adminTasks');
    try {
      const [staff, violations, priceTypes] = await Promise.all([
        Http.get('/api/staff-members'), Http.get('/api/violations', { status: 'PENDING' }), Http.get('/api/room-types')]);
      const uncovered = staff.buildings.filter(b => !b.dedicatedStaff.length);
      const noPrice = priceTypes.filter(p => p.monthlyPrice == null);
      const item = (icon, cls, n, text, href, cta) => `<div class="col-md-6 col-xl-3"><a href="${href}" class="text-decoration-none text-dark">
        <div class="border rounded-3 p-3 h-100 ${n ? '' : 'opacity-50'}"><div class="d-flex align-items-center gap-2"><i class="bi ${icon} fs-4 ${cls}"></i>
          <span class="fs-4 fw-bold">${n}</span></div><div class="small">${text}</div><div class="small fw-semibold text-primary mt-1">${cta} <i class="bi bi-arrow-right"></i></div></div></a></div>`;
      box.innerHTML = `<h6 class="fw-bold mb-3"><i class="bi bi-person-check me-1"></i>Việc cần quản trị viên xử lý</h6><div class="row g-3">
        ${item('bi-check2-square', 'text-warning', d.pendingApprovals, 'Đề xuất & yêu cầu chờ duyệt', 'approvals.html', 'Phê duyệt')}
        ${item('bi-person-plus', 'text-primary', staff.pendingRequests.length, 'Sự cố chưa có người nhận', 'staff.html', 'Giao việc')}
        ${item('bi-geo-alt', 'text-danger', uncovered.length, uncovered.length ? 'Tòa chưa có nhân viên riêng: ' + uncovered.map(b => b.building).join(', ') : 'Tòa chưa có nhân viên riêng', 'staff.html', 'Phân tòa')}
        ${item('bi-tags', 'text-secondary', noPrice.length, 'Loại phòng chưa có giá thuê', 'rooms.html', 'Cấu hình giá')}
      </div><div class="small text-muted mt-2"><i class="bi bi-eye me-1"></i>Vi phạm chưa xử lý: <b>${violations.length}</b> · Nghiệp vụ hằng ngày do nhân viên thực hiện, quản trị viên theo dõi ở chế độ giám sát.</div>`;
    } catch (e) { box.innerHTML = `<div class="text-danger small">${UI.esc(e.message)}</div>`; }
  };

  const renderStaff = d => {
    const r = d.rooms;
    const isAdmin = user.role === 'admin';
    root.innerHTML = `
      ${d.buildings ? `<div class="alert alert-light border small"><i class="bi bi-geo-alt me-1"></i>Số liệu trong khu bạn phụ trách: <b>tòa ${UI.esc(d.buildings.join(', '))}</b>.</div>` : ''}
      <div class="row g-3 mb-3">
        <div class="col-sm-6 col-xl-3">${UI.stat('bi-door-open-fill', 'g1', `${r.occupiedBeds}/${r.availableCapacity}`, 'Chỗ đang sử dụng', 'fs-5', `<div class="small text-muted">Lấp đầy ${r.utilizationRate}% · ${r.totalRooms} phòng</div>`)}</div>
        <div class="col-sm-6 col-xl-3">${UI.stat('bi-clipboard-check-fill', 'g2', d.pendingRegistrations, 'Đăng ký chờ duyệt')}</div>
        <div class="col-sm-6 col-xl-3">${UI.stat('bi-tools', 'g4', d.pendingRequests + d.inProgressRequests, 'Sự cố chưa xong', 'fs-5', `<div class="small text-muted">${d.pendingRequests} ${isAdmin ? 'chưa giao việc' : 'chờ tiếp nhận · ' + d.myAssignedRequests + ' việc của bạn'}</div>`)}</div>
        <div class="col-sm-6 col-xl-3">${UI.stat('bi-exclamation-triangle-fill', 'g3', d.overdueInvoices, 'Hóa đơn quá hạn', 'fs-5', `<div class="small text-danger">${UI.money(d.overdueAmount)}</div>`)}</div>
      </div>
      ${d.pendingApprovals ? `<div class="alert ${isAdmin ? 'alert-warning' : 'alert-info'} d-flex justify-content-between align-items-center">
        <span><i class="bi bi-check2-square me-2"></i>${isAdmin ? `Có <b>${d.pendingApprovals}</b> đề xuất đang chờ bạn duyệt.` : `Bạn có <b>${d.pendingApprovals}</b> đề xuất đang chờ quản trị viên duyệt.`}</span>
        ${link('approvals.html', isAdmin ? 'Duyệt ngay' : 'Xem')}</div>` : ''}
      ${isAdmin ? '' : '<div id="studentInbox"></div>'}
      ${isAdmin ? '<div class="card-x mb-3" id="adminTasks"><div class="text-muted small">Đang tải việc cần quản trị viên xử lý...</div></div>' : ''}
      <div class="row g-3">
        <div class="col-lg-4"><div class="card-x h-100"><h6 class="fw-bold">Tình trạng phòng</h6><canvas id="chRooms" height="220"></canvas></div></div>
        <div class="col-lg-4"><div class="card-x h-100">
          <div class="d-flex justify-content-between mb-2"><h6 class="fw-bold mb-0">Hợp đồng sắp hết hạn</h6>${link('contracts.html', 'Xem')}</div>
          <ul class="list-unstyled mb-0">${d.expiringContracts.slice(0, 6).map(c => `<li class="d-flex justify-content-between py-2 border-bottom">
            <span>${UI.esc(c.studentName)}<div class="small text-muted">${UI.esc(c.contractCode)} · ${UI.esc(c.roomCode || '—')}</div></span>
            <span class="small text-danger fw-semibold">${c.daysRemaining} ngày</span></li>`).join('') || '<li class="text-muted small py-2">Không có hợp đồng sắp hết hạn</li>'}</ul>
        </div></div>
        <div class="col-lg-4"><div class="card-x h-100">
          <div class="d-flex justify-content-between mb-2"><h6 class="fw-bold mb-0">Sự cố ưu tiên cao</h6>${link('requests.html', 'Xử lý')}</div>
          <ul class="list-unstyled mb-0">${d.urgentRequests.map(q => `<li class="py-2 border-bottom">${UI.esc(q.title)}
            <div class="small text-muted">${UI.esc(q.roomCode)} · ${UI.esc(q.studentName)} · ${UI.datetime(q.createdAt)}</div></li>`).join('') || '<li class="text-muted small py-2">Không có sự cố khẩn</li>'}</ul>
        </div></div>
      </div>`;
    if (isAdmin) loadAdminTasks(d);
    else Http.get('/api/approvals/student-requests').then(rows => {
      if (rows.length) document.getElementById('studentInbox').innerHTML = `<div class="alert alert-warning d-flex justify-content-between align-items-center">
        <span><i class="bi bi-inbox me-2"></i>Có <b>${rows.length}</b> yêu cầu của sinh viên đang chờ bạn xử lý.</span>${link('approvals.html', 'Xử lý ngay')}</div>`;
    }).catch(() => { });
    if (window.Chart) {
      new Chart(document.getElementById('chRooms'), {
        type: 'doughnut',
        data: {
          labels: ['Trống', 'Đang ở (còn chỗ)', 'Đã đầy', 'Bảo trì', 'Ngừng dùng'],
          datasets: [{ data: [r.emptyRooms, r.occupiedRooms - r.fullRooms, r.fullRooms, r.maintenanceRooms, r.inactiveRooms],
            backgroundColor: ['#22c55e', '#3b82f6', '#6366f1', '#f59e0b', '#9ca3af'] }]
        },
        options: { plugins: { legend: { position: 'bottom' } } }
      });
    }
  };

  // Luôn lấy số liệu mới: tải lại khi quay lại tab, khi có thông báo mới và định kỳ 60 giây.
  let loading = false;
  const load = async () => {
    if (loading) return;
    loading = true;
    try {
      const d = await Http.get('/api/dashboard');
      if (window.Chart) Chart.getChart('chRooms')?.destroy();
      (user.role === 'student' ? renderStudent : renderStaff)(d);
    } catch (e) {
      root.innerHTML = `<div class="alert alert-danger">${UI.esc(e.message)}</div>`;
    } finally { loading = false; }
  };
  load();
  window.addEventListener('ktx:data-changed', load);
  document.addEventListener('visibilitychange', () => { if (!document.hidden) load(); });
  setInterval(() => { if (!document.hidden) load(); }, 60000);
})();
