(() => {
  const user = Layout.mount('reports', 'Thống kê & báo cáo');
  if (!user) return;
  const isAdmin = can('reports.finance');
  const root = document.getElementById('content');
  const charts = {};
  const shiftPeriod = (p, n) => { const [y, m] = p.split('-').map(Number); const t = y * 12 + (m - 1) + n; return `${Math.floor(t / 12)}-${String(t % 12 + 1).padStart(2, '0')}`; };
  const presetRange = kind => {
    const cur = UI.currentPeriod();
    const [y, m] = cur.split('-').map(Number);
    if (kind === 'month') return [cur, cur];
    if (kind === 'quarter') { const q0 = Math.floor((m - 1) / 3) * 3 + 1; return [`${y}-${String(q0).padStart(2, '0')}`, `${y}-${String(q0 + 2).padStart(2, '0')}`]; }
    if (kind === 'year') return [`${y}-01`, `${y}-12`];
    return [shiftPeriod(cur, -5), cur];
  };
  const [defFrom, defTo] = presetRange('6m');
  const state = { tab: 'students', faculty: '', className: '', floor: '', roomType: '', roomStatus: '', from: defFrom, to: defTo };
  let quiet = false;   // tự làm mới: không hiện vòng quay, giữ nguyên màn hình
  const data = {};

  root.innerHTML = `
    <div class="d-flex flex-wrap justify-content-between gap-2 mb-3">
      <ul class="nav nav-pills gap-2">
        <li class="nav-item"><button class="nav-link active" data-tab="students"><i class="bi bi-people me-1"></i>Sinh viên</button></li>
        <li class="nav-item"><button class="nav-link" data-tab="rooms"><i class="bi bi-door-open me-1"></i>Sử dụng phòng</button></li>
        ${isAdmin ? '<li class="nav-item"><button class="nav-link" data-tab="finance"><i class="bi bi-graph-up-arrow me-1"></i>Doanh thu & công nợ</button></li>' : ''}
      </ul>
      <div class="d-flex flex-wrap gap-2 align-items-center">
        <span class="small text-muted" id="updatedAt"></span>
        <button class="btn btn-outline-secondary" id="btnRefresh" title="Làm mới số liệu"><i class="bi bi-arrow-clockwise"></i></button>
        <button class="btn btn-outline-success" id="btnCsv"><i class="bi bi-filetype-csv me-1"></i>Xuất CSV</button>
        <button class="btn btn-outline-primary" onclick="window.print()"><i class="bi bi-printer me-1"></i>In báo cáo</button>
      </div>
    </div>
    <div id="pane"></div>`;

  const pane = root.querySelector('#pane');
  const skeleton = `<div class="row g-3 mb-3">${'<div class="col-md-3"><div class="card-x"><span class="sk mb-2" style="width:40%;height:22px"></span><span class="sk" style="width:70%"></span></div></div>'.repeat(4)}</div>
    <div class="row g-3"><div class="col-lg-5"><div class="card-x"><span class="sk" style="height:220px;border-radius:12px"></span></div></div>
    <div class="col-lg-7"><div class="card-x"><span class="sk" style="height:220px;border-radius:12px"></span></div></div></div>`;
  const begin = () => { if (!quiet) pane.innerHTML = skeleton; };
  const stamp = () => { root.querySelector('#updatedAt').textContent = 'Cập nhật ' + new Date().toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit', second: '2-digit' }); };
  const moreLink = (href, text) => `<a class="small text-decoration-none" href="${href}">${text} <i class="bi bi-arrow-right"></i></a>`;
  const fail = msg => `<div class="card-x text-center text-danger py-5">${UI.esc(msg)}</div>`;
  const chart = (id, cfg) => { if (charts[id]) charts[id].destroy(); const el = document.getElementById(id); if (el) charts[id] = new Chart(el, cfg); };
  const select = (id, values, selected, all) => `<select id="${id}" class="form-select" style="width:auto"><option value="">${all}</option>${values.map(v => `<option value="${UI.esc(v)}" ${String(v) === String(selected) ? 'selected' : ''}>${UI.esc(v)}</option>`).join('')}</select>`;
  const uniq = arr => [...new Set(arr.filter(v => v !== null && v !== undefined && v !== ''))].sort();

  const renderStudents = async () => {
    begin();
    try {
      const r = data.students = await Http.get('/api/reports/students', { faculty: state.faculty, className: state.className });
      if (!data.allStudents) data.allStudents = r.students;
      pane.innerHTML = `
        <div class="card-x mb-3 d-flex flex-wrap gap-2 align-items-center">
          ${select('sFaculty', uniq(data.allStudents.map(s => s.faculty)), state.faculty, 'Tất cả khoa')}
          ${select('sClass', uniq(data.allStudents.map(s => s.className)), state.className, 'Tất cả lớp')}
          <span class="ms-auto">${moreLink('students.html', 'Danh sách chi tiết ở Quản lý sinh viên')}</span>
        </div>
        <div class="row g-3 mb-3">
          <div class="col-md-3">${UI.stat('bi-people-fill', 'g1', UI.num(r.total), 'Tổng sinh viên có hồ sơ')}</div>
          <div class="col-md-3">${UI.stat('bi-house-check-fill', 'g2', UI.num(r.residing), 'Đang cư trú')}</div>
          <div class="col-md-3">${UI.stat('bi-hourglass-split', 'g3', UI.num(r.unassigned), 'Chưa được phân phòng')}</div>
          <div class="col-md-3">${UI.stat('bi-box-arrow-right', 'g4', UI.num(r.ended), 'Đã kết thúc cư trú')}</div>
        </div>
        <div class="row g-3">
          <div class="col-lg-7"><div class="card-x h-100"><h3 class="h6 fw-bold">Sinh viên đang cư trú theo khoa</h3>
            ${Object.keys(r.residingByFaculty).length ? '<canvas id="cFaculty" height="200"></canvas>' : '<div class="text-muted text-center py-5">Không có dữ liệu phù hợp</div>'}</div></div>
          <div class="col-lg-5"><div class="card-x h-100"><h3 class="h6 fw-bold">Tình trạng cư trú</h3><canvas id="cResidence" height="220"></canvas></div></div>
        </div>`;
      chart('cFaculty', { type: 'bar', data: { labels: Object.keys(r.residingByFaculty), datasets: [{ label: 'Sinh viên', data: Object.values(r.residingByFaculty), backgroundColor: '#6a5af9', borderRadius: 8 }] },
        options: { animation: !quiet, plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true, ticks: { precision: 0 } } } } });
      chart('cResidence', { type: 'doughnut', data: { labels: ['Đang cư trú', 'Chưa phân phòng', 'Đã kết thúc cư trú', 'Ngừng hoạt động'],
        datasets: [{ data: [r.residing, r.unassigned, r.ended, r.inactive], backgroundColor: ['#12b981', '#f59e0b', '#6a5af9', '#9ca3af'] }] },
        options: { animation: !quiet, plugins: { legend: { position: 'bottom' } } } });
      pane.querySelector('#sFaculty').onchange = e => { state.faculty = e.target.value; renderStudents(); };
      pane.querySelector('#sClass').onchange = e => { state.className = e.target.value; renderStudents(); };
      stamp();
    } catch (e) { if (!quiet) pane.innerHTML = fail(e.message); }
  };

  const renderRooms = async () => {
    begin();
    try {
      const [r, bs] = await Promise.all([
        Http.get('/api/reports/rooms', { floor: state.floor, roomType: state.roomType, status: state.roomStatus }),
        Http.get('/api/rooms/page', { limit: 1 })
      ]);
      data.rooms = r;
      data.buildings = Object.entries((bs.summary && bs.summary.byBuilding) || {});
      if (!data.allRooms) data.allRooms = r.rooms;
      pane.innerHTML = `
        <div class="card-x mb-3 d-flex flex-wrap gap-2 align-items-center">
          ${select('rFloor', uniq(data.allRooms.map(x => x.floorNumber)), state.floor, 'Tất cả tầng')}
          ${select('rType', uniq(data.allRooms.map(x => x.roomType)), state.roomType, 'Tất cả loại phòng')}
          <select id="rStatus" class="form-select" style="width:auto">${UI.options('room', state.roomStatus, 'Tất cả trạng thái')}</select>
          <span class="ms-auto">${moreLink('rooms.html', 'Danh sách phòng chi tiết ở Quản lý phòng')}</span>
        </div>
        <div class="row g-3 mb-3">
          <div class="col-md-3">${UI.stat('bi-building', 'g1', UI.num(r.totalRooms), `Tổng phòng · ${UI.num(r.emptyRooms)} trống hoàn toàn`)}</div>
          <div class="col-md-3">${UI.stat('bi-people-fill', 'g2', UI.num(r.occupiedRooms), `Phòng có người ở · ${UI.num(r.fullRooms)} đã đầy`)}</div>
          <div class="col-md-3">${UI.stat('bi-tools', 'g3', UI.num(r.maintenanceRooms), `Đang bảo trì · ${UI.num(r.inactiveRooms)} ngừng sử dụng`)}</div>
          <div class="col-md-3">${UI.stat('bi-pie-chart-fill', 'g4', `${UI.num(r.utilizationRate)}%`, `Tỷ lệ sử dụng (${UI.num(r.occupiedBeds)}/${UI.num(r.availableCapacity)} chỗ)`)}</div>
        </div>
        <div class="row g-3">
          <div class="col-lg-4"><div class="card-x h-100"><h3 class="h6 fw-bold">Tình trạng phòng</h3><canvas id="cRooms" height="230"></canvas>
            <div class="form-text">Tỷ lệ sử dụng = số người đang ở / tổng sức chứa khả dụng (không tính phòng bảo trì, ngừng sử dụng).</div></div></div>
          <div class="col-lg-8"><div class="card-x h-100"><h3 class="h6 fw-bold">Sức chứa theo tòa</h3>
            <div class="table-responsive"><table class="table table-x table-sm">
              <thead><tr><th>Tòa</th><th class="text-end">Số phòng</th><th class="text-end">Sức chứa</th><th class="text-end">Đang ở</th><th class="text-end">Còn trống</th><th style="width:200px">Lấp đầy</th></tr></thead>
              <tbody>${data.buildings.map(([b, x]) => { const pct = x.capacity ? Math.round(x.occupied * 1000 / x.capacity) / 10 : 0; return `<tr>
                <td class="fw-semibold">Tòa ${UI.esc(b)}</td><td class="text-end">${UI.num(x.rooms)}</td><td class="text-end">${UI.num(x.capacity)}</td>
                <td class="text-end">${UI.num(x.occupied)}</td><td class="text-end text-success fw-semibold">${UI.num(x.free)}</td>
                <td><div class="d-flex align-items-center gap-2"><div class="progress flex-grow-1" style="height:8px"><div class="progress-bar ${pct >= 95 ? 'bg-danger' : ''}" style="width:${pct}%"></div></div><span class="small">${pct}%</span></div></td></tr>`; }).join('') || UI.empty(6)}</tbody></table></div></div></div>
        </div>`;
      const partial = r.occupiedRooms - r.fullRooms;
      chart('cRooms', { type: 'doughnut', data: { labels: ['Trống hoàn toàn', 'Có người, còn chỗ', 'Đã đầy', 'Bảo trì', 'Ngừng sử dụng'],
        datasets: [{ data: [r.emptyRooms, partial, r.fullRooms, r.maintenanceRooms, r.inactiveRooms], backgroundColor: ['#12b981', '#6a5af9', '#ef4444', '#f59e0b', '#9ca3af'] }] },
        options: { animation: !quiet, plugins: { legend: { position: 'bottom' } } } });
      pane.querySelector('#rFloor').onchange = e => { state.floor = e.target.value; renderRooms(); };
      pane.querySelector('#rType').onchange = e => { state.roomType = e.target.value; renderRooms(); };
      pane.querySelector('#rStatus').onchange = e => { state.roomStatus = e.target.value; renderRooms(); };
      stamp();
    } catch (e) { if (!quiet) pane.innerHTML = fail(e.message); }
  };

  const renderFinance = async () => {
    begin();
    try {
      const r = data.finance = await Http.get('/api/reports/finance', { from: state.from, to: state.to });
      const hasData = Number(r.totalInvoiced) > 0 || Number(r.cashCollected) > 0;
      pane.innerHTML = `
        <div class="card-x mb-3 d-flex flex-wrap gap-2 align-items-center">
          <select id="fPreset" class="form-select" style="width:auto">
            <option value="">Khoảng tùy chọn</option><option value="month">Tháng này</option><option value="quarter">Quý này</option>
            <option value="year">Năm nay</option><option value="6m">6 tháng gần nhất</option></select>
          <label class="small fw-semibold">Từ kỳ</label><input id="fFrom" type="month" class="form-control" style="width:auto" value="${state.from}">
          <label class="small fw-semibold">đến kỳ</label><input id="fTo" type="month" class="form-control" style="width:auto" value="${state.to}">
          <span class="small text-muted ms-2">Công nợ tính tại ngày ${UI.date(r.asOf)}</span>
        </div>
        ${hasData ? '' : '<div class="alert alert-secondary">Không có hóa đơn hoặc khoản thu nào trong khoảng thời gian đã chọn.</div>'}
        <div class="row g-3 mb-3">
          <div class="col-md-4 col-xl-2">${UI.stat('bi-receipt', 'g1', UI.money(r.totalInvoiced), 'Tổng hóa đơn phát hành', 'fs-6')}</div>
          <div class="col-md-4 col-xl-2">${UI.stat('bi-cash-stack', 'g2', UI.money(r.paidOnInvoices), 'Đã thu trên các hóa đơn', 'fs-6')}</div>
          <div class="col-md-4 col-xl-2">${UI.stat('bi-exclamation-circle-fill', 'g4', UI.money(r.outstanding), 'Chưa thanh toán', 'fs-6')}</div>
          <div class="col-md-4 col-xl-2">${UI.stat('bi-alarm-fill', 'g4', UI.money(r.overdueAmount), 'Quá hạn thanh toán', 'fs-6')}</div>
          <div class="col-md-4 col-xl-2">${UI.stat('bi-percent', 'g3', `${UI.num(r.collectionRate)}%`, 'Tỷ lệ thu tiền', 'fs-6')}</div>
          <div class="col-md-4 col-xl-2">${UI.stat('bi-wallet2', 'g2', UI.money(r.cashCollected), 'Thực thu trong khoảng (theo ngày trả)', 'fs-6')}</div>
        </div>
        <div class="row g-3 mb-3">
          <div class="col-lg-8"><div class="card-x h-100"><h3 class="h6 fw-bold">Phát hành và thực thu theo tháng</h3><canvas id="cMonthly" height="140"></canvas></div></div>
          <div class="col-lg-4"><div class="card-x h-100"><h3 class="h6 fw-bold">Giá trị hóa đơn theo loại phí</h3><canvas id="cFee" height="220"></canvas>
            <div class="small text-muted mt-2">Hóa đơn: ${Object.entries(r.invoiceCountByStatus).filter(([, v]) => v).map(([k, v]) => `${UI.label('invoice', k)} ${v}`).join(' · ') || '—'}</div></div></div>
        </div>
        <div class="card-x"><div class="d-flex justify-content-between align-items-center mb-2"><h3 class="h6 fw-bold mb-0">10 khoản nợ lớn nhất (trên ${UI.num(r.debtors.length)} hóa đơn còn nợ)</h3>
          ${moreLink('payments.html', 'Xem và thu tiền ở Quản lý thanh toán')}</div>
          <div class="table-responsive"><table class="table table-x table-sm">
            <thead><tr><th>Hóa đơn</th><th>Sinh viên</th><th>Kỳ</th><th class="text-end">Tổng</th><th class="text-end">Đã trả</th><th class="text-end">Còn nợ</th><th>Hạn</th><th>Trạng thái</th></tr></thead>
            <tbody>${[...r.debtors].sort((a, b) => Number(b.remainingAmount) - Number(a.remainingAmount)).slice(0, 10).map(d => `<tr class="${d.overdue ? 'table-danger' : ''}"><td>${UI.esc(d.invoiceCode)}</td><td>${UI.esc(d.studentName)} (${UI.esc(d.studentCode)})</td>
              <td>${UI.period(d.billingPeriod)}</td><td class="text-end">${UI.money(d.totalAmount)}</td><td class="text-end">${UI.money(d.paidAmount)}</td>
              <td class="text-end fw-semibold text-danger">${UI.money(d.remainingAmount)}</td><td>${UI.date(d.dueDate)}</td>
              <td>${UI.badge('invoice', d.status)}${d.overdue ? ' <span class="badge-s b-red">Quá hạn</span>' : ''}</td></tr>`).join('') || UI.empty(8, 'Không có sinh viên còn nợ')}</tbody></table></div>
          <div class="form-text">Xuất CSV để lấy đủ danh sách công nợ.</div></div>`;
      chart('cMonthly', { type: 'bar', data: { labels: r.monthly.map(m => UI.period(m.period)), datasets: [
        { label: 'Phát hành', data: r.monthly.map(m => Number(m.invoiced)), backgroundColor: '#8b7bff', borderRadius: 6 },
        { label: 'Thực thu', data: r.monthly.map(m => Number(m.collected)), backgroundColor: '#12b981', borderRadius: 6 }] },
        options: { animation: !quiet, plugins: { tooltip: { callbacks: { label: c => `${c.dataset.label}: ${UI.money(c.raw)}` } } }, scales: { y: { beginAtZero: true, ticks: { callback: v => UI.num(v) } } } } });
      chart('cFee', { type: 'pie', data: { labels: Object.keys(r.invoicedByFeeType).map(k => UI.label('fee', k)),
        datasets: [{ data: Object.values(r.invoicedByFeeType).map(Number), backgroundColor: ['#6a5af9', '#f59e0b', '#3b82f6', '#9ca3af'] }] },
        options: { animation: !quiet, plugins: { legend: { position: 'bottom' }, tooltip: { callbacks: { label: c => `${c.label}: ${UI.money(c.raw)}` } } } } });
      stamp();
      const reload = () => {
        const f = pane.querySelector('#fFrom').value, t = pane.querySelector('#fTo').value;
        if (f && t && f > t) { UI.toast('Kỳ bắt đầu phải trước hoặc bằng kỳ kết thúc', 'error'); return; }
        state.from = f; state.to = t; renderFinance();
      };
      pane.querySelector('#fFrom').onchange = reload;
      pane.querySelector('#fTo').onchange = reload;
      pane.querySelector('#fPreset').onchange = e => {
        if (!e.target.value) return;
        [state.from, state.to] = presetRange(e.target.value);
        renderFinance();
      };
    } catch (e) { if (!quiet) pane.innerHTML = fail(e.message); }
  };

  const exporters = {
    students: () => data.students && UI.csv('thong-ke-sinh-vien.csv', ['Mã SV', 'Họ tên', 'Lớp', 'Khoa', 'Phòng', 'Nhóm'],
      data.students.students.map(s => [s.studentCode, s.fullName, s.className, s.faculty, s.roomCode, UI.label('group', s.group)])),
    rooms: () => data.rooms && UI.csv('thong-ke-phong.csv', ['Phòng', 'Loại', 'Tầng', 'Sức chứa', 'Đang ở', 'Còn trống', 'Trạng thái'],
      data.rooms.rooms.map(x => [x.roomCode, x.roomType, x.floorNumber, x.capacity, x.occupied, x.free, UI.label('room', x.status) + (x.full ? ' (đầy)' : '')])),
    finance: () => data.finance && UI.csv(`cong-no-${state.from}_${state.to}.csv`, ['Hóa đơn', 'Mã SV', 'Sinh viên', 'Kỳ', 'Tổng', 'Đã trả', 'Còn nợ', 'Hạn', 'Quá hạn'],
      data.finance.debtors.map(d => [d.invoiceCode, d.studentCode, d.studentName, d.billingPeriod, d.totalAmount, d.paidAmount, d.remainingAmount, d.dueDate, d.overdue ? 'Có' : 'Không']))
  };
  const renderers = { students: renderStudents, rooms: renderRooms, finance: renderFinance };

  root.querySelector('#btnCsv').onclick = () => exporters[state.tab]();
  root.querySelectorAll('[data-tab]').forEach(btn => btn.onclick = () => {
    root.querySelectorAll('[data-tab]').forEach(b => b.classList.toggle('active', b === btn));
    state.tab = btn.dataset.tab;
    renderers[state.tab]();
  });
  // Tự làm mới mỗi 30 giây khi đang mở trang (bỏ qua lúc người dùng đang chọn bộ lọc), và khi quay lại tab
  const refresh = async () => {
    if (document.hidden) return;
    const a = document.activeElement;
    if (a && pane.contains(a) && /^(SELECT|INPUT)$/.test(a.tagName)) return;
    quiet = true;
    try { await renderers[state.tab](); } finally { quiet = false; }
  };
  setInterval(refresh, 30000);
  document.addEventListener('visibilitychange', () => { if (!document.hidden) refresh(); });
  root.querySelector('#btnRefresh').onclick = () => renderers[state.tab]();
  renderStudents();
})();
