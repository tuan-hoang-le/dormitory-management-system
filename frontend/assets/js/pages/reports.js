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
  const state = { tab: 'students', faculty: '', className: '', group: '', floor: '', roomType: '', roomStatus: '', from: defFrom, to: defTo, aFloor: '', aType: '', aQ: '', minFree: 1 };
  const data = {};

  root.innerHTML = `
    <div class="d-flex flex-wrap justify-content-between gap-2 mb-3">
      <ul class="nav nav-pills gap-2">
        <li class="nav-item"><button class="nav-link active" data-tab="students"><i class="bi bi-people me-1"></i>Sinh viên</button></li>
        <li class="nav-item"><button class="nav-link" data-tab="rooms"><i class="bi bi-door-open me-1"></i>Sử dụng phòng</button></li>
        ${isAdmin ? '<li class="nav-item"><button class="nav-link" data-tab="finance"><i class="bi bi-graph-up-arrow me-1"></i>Doanh thu & công nợ</button></li>' : ''}
        <li class="nav-item"><button class="nav-link" data-tab="available"><i class="bi bi-door-closed me-1"></i>Phòng còn chỗ</button></li>
      </ul>
      <div class="d-flex gap-2">
        <button class="btn btn-outline-success" id="btnCsv"><i class="bi bi-filetype-csv me-1"></i>Xuất CSV</button>
        <button class="btn btn-outline-primary" onclick="window.print()"><i class="bi bi-printer me-1"></i>In báo cáo</button>
      </div>
    </div>
    <div id="pane"></div>`;

  const pane = root.querySelector('#pane');
  const spinner = '<div class="card-x text-center py-5"><span class="spinner-border"></span></div>';
  const fail = msg => `<div class="card-x text-center text-danger py-5">${UI.esc(msg)}</div>`;
  const chart = (id, cfg) => { if (charts[id]) charts[id].destroy(); const el = document.getElementById(id); if (el) charts[id] = new Chart(el, cfg); };
  const select = (id, values, selected, all, ariaLabel) => `<select id="${id}" class="form-select" aria-label="${UI.esc(ariaLabel || all)}" style="width:auto"><option value="">${all}</option>${values.map(v => `<option value="${UI.esc(v)}" ${String(v) === String(selected) ? 'selected' : ''}>${UI.esc(v)}</option>`).join('')}</select>`;
  const uniq = arr => [...new Set(arr.filter(v => v !== null && v !== undefined && v !== ''))].sort();

  const renderStudents = async () => {
    pane.innerHTML = spinner;
    try {
      const r = data.students = await Http.get('/api/reports/students', { faculty: state.faculty, className: state.className });
      if (!data.allStudents) data.allStudents = r.students;
      const rows = r.students.filter(s => !state.group || s.group === state.group);
      pane.innerHTML = `
        <div class="card-x mb-3 d-flex flex-wrap gap-2">
          ${select('sFaculty', uniq(data.allStudents.map(s => s.faculty)), state.faculty, 'Tất cả khoa')}
          ${select('sClass', uniq(data.allStudents.map(s => s.className)), state.className, 'Tất cả lớp')}
        </div>
        <div class="row g-3 mb-3">
          <div class="col-md-3">${UI.stat('bi-people-fill', 'g1', r.total, 'Tổng sinh viên có hồ sơ')}</div>
          <div class="col-md-3">${UI.stat('bi-house-check-fill', 'g2', r.residing, 'Đang cư trú')}</div>
          <div class="col-md-3">${UI.stat('bi-hourglass-split', 'g3', r.unassigned, 'Chưa được phân phòng')}</div>
          <div class="col-md-3">${UI.stat('bi-box-arrow-right', 'g4', r.ended, 'Đã kết thúc cư trú')}</div>
        </div>
        <div class="row g-3">
          <div class="col-lg-5"><div class="card-x h-100"><h3 class="h6 fw-bold">Sinh viên đang cư trú theo khoa</h3>
            ${Object.keys(r.residingByFaculty).length ? '<canvas id="cFaculty" height="220"></canvas>' : '<div class="text-muted text-center py-5">Không có dữ liệu phù hợp</div>'}</div></div>
          <div class="col-lg-7"><div class="card-x h-100">
            <div class="d-flex justify-content-between align-items-center mb-2"><h3 class="h6 fw-bold mb-0">Danh sách sinh viên</h3>
              <select id="sGroup" class="form-select form-select-sm" aria-label="Lọc nhóm cư trú" style="width:auto">${UI.options('group', state.group, 'Tất cả nhóm')}</select></div>
            <div class="table-responsive" style="max-height:420px"><table class="table table-x table-sm">
              <thead><tr><th>Mã SV</th><th>Họ tên</th><th>Lớp</th><th>Khoa</th><th>Phòng</th><th>Nhóm</th></tr></thead>
              <tbody>${rows.map(s => `<tr><td>${UI.esc(s.studentCode)}</td><td>${UI.esc(s.fullName)}</td><td>${UI.esc(s.className || '—')}</td>
                <td>${UI.esc(s.faculty || '—')}</td><td>${UI.esc(s.roomCode || '—')}</td><td>${UI.badge('group', s.group)}</td></tr>`).join('') || UI.empty(6)}</tbody></table></div></div></div>
        </div>`;
      chart('cFaculty', { type: 'bar', data: { labels: Object.keys(r.residingByFaculty), datasets: [{ label: 'Sinh viên', data: Object.values(r.residingByFaculty), backgroundColor: '#6a5af9', borderRadius: 8 }] },
        options: { plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true, ticks: { precision: 0 } } } } });
      pane.querySelector('#sFaculty').onchange = e => { state.faculty = e.target.value; renderStudents(); };
      pane.querySelector('#sClass').onchange = e => { state.className = e.target.value; renderStudents(); };
      pane.querySelector('#sGroup').onchange = e => { state.group = e.target.value; renderStudents(); };
    } catch (e) { pane.innerHTML = fail(e.message); }
  };

  const renderRooms = async () => {
    pane.innerHTML = spinner;
    try {
      const r = data.rooms = await Http.get('/api/reports/rooms', { floor: state.floor, roomType: state.roomType, status: state.roomStatus });
      if (!data.allRooms) data.allRooms = r.rooms;
      pane.innerHTML = `
        <div class="card-x mb-3 d-flex flex-wrap gap-2">
          ${select('rFloor', uniq(data.allRooms.map(x => x.floorNumber)), state.floor, 'Tất cả tầng')}
          ${select('rType', uniq(data.allRooms.map(x => x.roomType)), state.roomType, 'Tất cả loại phòng')}
          <select id="rStatus" class="form-select" aria-label="Lọc trạng thái phòng" style="width:auto">${UI.options('room', state.roomStatus, 'Tất cả trạng thái')}</select>
        </div>
        <div class="row g-3 mb-3">
          <div class="col-md-3">${UI.stat('bi-building', 'g1', r.totalRooms, `Tổng phòng · ${r.emptyRooms} trống hoàn toàn`)}</div>
          <div class="col-md-3">${UI.stat('bi-people-fill', 'g2', r.occupiedRooms, `Phòng có người ở · ${r.fullRooms} đã đầy`)}</div>
          <div class="col-md-3">${UI.stat('bi-tools', 'g3', r.maintenanceRooms, `Đang bảo trì · ${r.inactiveRooms} ngừng sử dụng`)}</div>
          <div class="col-md-3">${UI.stat('bi-pie-chart-fill', 'g4', `${UI.num(r.utilizationRate)}%`, `Tỷ lệ sử dụng (${r.occupiedBeds}/${r.availableCapacity} chỗ)`)}</div>
        </div>
        <div class="row g-3">
          <div class="col-lg-4"><div class="card-x h-100"><h3 class="h6 fw-bold">Tình trạng phòng</h3><canvas id="cRooms" height="230"></canvas>
            <div class="form-text">Tỷ lệ sử dụng = số người đang ở / tổng sức chứa khả dụng (không tính phòng bảo trì, ngừng sử dụng).</div></div></div>
          <div class="col-lg-8"><div class="card-x h-100"><h3 class="h6 fw-bold">Chi tiết phòng</h3>
            <div class="table-responsive" style="max-height:420px"><table class="table table-x table-sm">
              <thead><tr><th>Phòng</th><th>Loại</th><th>Tầng</th><th>Sức chứa</th><th>Đang ở</th><th>Còn trống</th><th style="width:140px">Lấp đầy</th><th>Trạng thái</th></tr></thead>
              <tbody>${r.rooms.map(x => { const pct = x.capacity ? Math.round(x.occupied * 100 / x.capacity) : 0; return `<tr>
                <td class="fw-semibold">${UI.esc(x.roomCode)}</td><td>${UI.esc(x.roomType || '—')}</td><td>${x.floorNumber ?? '—'}</td>
                <td>${x.capacity}</td><td>${x.occupied}</td><td>${x.free}</td>
                <td><div class="progress" style="height:8px"><div class="progress-bar ${x.full ? 'bg-danger' : ''}" style="width:${pct}%"></div></div></td>
                <td>${UI.badge('room', x.status)}${x.full ? ' <span class="badge-s b-red">Đầy</span>' : ''}</td></tr>`; }).join('') || UI.empty(8)}</tbody></table></div></div></div>
        </div>`;
      const partial = r.occupiedRooms - r.fullRooms;
      chart('cRooms', { type: 'doughnut', data: { labels: ['Trống hoàn toàn', 'Có người, còn chỗ', 'Đã đầy', 'Bảo trì', 'Ngừng sử dụng'],
        datasets: [{ data: [r.emptyRooms, partial, r.fullRooms, r.maintenanceRooms, r.inactiveRooms], backgroundColor: ['#12b981', '#6a5af9', '#ef4444', '#f59e0b', '#9ca3af'] }] },
        options: { plugins: { legend: { position: 'bottom' } } } });
      pane.querySelector('#rFloor').onchange = e => { state.floor = e.target.value; renderRooms(); };
      pane.querySelector('#rType').onchange = e => { state.roomType = e.target.value; renderRooms(); };
      pane.querySelector('#rStatus').onchange = e => { state.roomStatus = e.target.value; renderRooms(); };
    } catch (e) { pane.innerHTML = fail(e.message); }
  };

  const renderFinance = async () => {
    pane.innerHTML = spinner;
    try {
      const r = data.finance = await Http.get('/api/reports/finance', { from: state.from, to: state.to });
      const hasData = Number(r.totalInvoiced) > 0 || Number(r.cashCollected) > 0;
      pane.innerHTML = `
        <div class="card-x mb-3 d-flex flex-wrap gap-2 align-items-center">
          <select id="fPreset" class="form-select" aria-label="Chọn nhanh khoảng thời gian" style="width:auto">
            <option value="">Khoảng tùy chọn</option><option value="month">Tháng này</option><option value="quarter">Quý này</option>
            <option value="year">Năm nay</option><option value="6m">6 tháng gần nhất</option></select>
          <label class="small fw-semibold" for="fFrom">Từ kỳ</label><input id="fFrom" type="month" class="form-control" style="width:auto" value="${state.from}">
          <label class="small fw-semibold" for="fTo">đến kỳ</label><input id="fTo" type="month" class="form-control" style="width:auto" value="${state.to}">
          <span class="small text-muted ms-2">Công nợ tính tại ngày ${UI.date(r.asOf)}</span>
        </div>
        ${hasData ? '' : '<div class="alert alert-secondary">Không có hóa đơn hoặc khoản thu nào trong khoảng thời gian đã chọn.</div>'}
        <div class="row g-3 mb-3">
          <div class="col-md-6 col-xl-4">${UI.stat('bi-receipt', 'g1', UI.money(r.totalInvoiced), 'Tổng hóa đơn phát hành', 'fs-5')}</div>
          <div class="col-md-6 col-xl-4">${UI.stat('bi-cash-stack', 'g2', UI.money(r.paidOnInvoices), 'Đã thu trên các hóa đơn', 'fs-5')}</div>
          <div class="col-md-6 col-xl-4">${UI.stat('bi-exclamation-circle-fill', 'g4', UI.money(r.outstanding), 'Chưa thanh toán', 'fs-5')}</div>
          <div class="col-md-6 col-xl-4">${UI.stat('bi-alarm-fill', 'g4', UI.money(r.overdueAmount), 'Quá hạn thanh toán', 'fs-5')}</div>
          <div class="col-md-6 col-xl-4">${UI.stat('bi-percent', 'g3', `${UI.num(r.collectionRate)}%`, 'Tỷ lệ thu tiền', 'fs-5')}</div>
          <div class="col-md-6 col-xl-4">${UI.stat('bi-wallet2', 'g2', UI.money(r.cashCollected), 'Thực thu trong khoảng (theo ngày trả)', 'fs-5')}</div>
        </div>
        <div class="row g-3 mb-3">
          <div class="col-lg-8"><div class="card-x h-100"><h3 class="h6 fw-bold">Phát hành và thực thu theo tháng</h3><canvas id="cMonthly" height="140"></canvas></div></div>
          <div class="col-lg-4"><div class="card-x h-100"><h3 class="h6 fw-bold">Giá trị hóa đơn theo loại phí</h3><canvas id="cFee" height="220"></canvas>
            <div class="small text-muted mt-2">Hóa đơn: ${Object.entries(r.invoiceCountByStatus).filter(([, v]) => v).map(([k, v]) => `${UI.label('invoice', k)} ${v}`).join(' · ') || '—'}</div></div></div>
        </div>
        <div class="card-x"><h3 class="h6 fw-bold">Sinh viên còn nợ (${r.debtors.length})</h3>
          <div class="table-responsive"><table class="table table-x table-sm">
            <thead><tr><th>Hóa đơn</th><th>Sinh viên</th><th>Kỳ</th><th class="text-end">Tổng</th><th class="text-end">Đã trả</th><th class="text-end">Còn nợ</th><th>Hạn</th><th>Trạng thái</th></tr></thead>
            <tbody>${r.debtors.map(d => `<tr class="${d.overdue ? 'table-danger' : ''}"><td>${UI.esc(d.invoiceCode)}</td><td>${UI.esc(d.studentName)} (${UI.esc(d.studentCode)})</td>
              <td>${UI.period(d.billingPeriod)}</td><td class="text-end">${UI.money(d.totalAmount)}</td><td class="text-end">${UI.money(d.paidAmount)}</td>
              <td class="text-end fw-semibold text-danger">${UI.money(d.remainingAmount)}</td><td>${UI.date(d.dueDate)}</td>
              <td>${UI.badge('invoice', d.status)}${d.overdue ? ' <span class="badge-s b-red">Quá hạn</span>' : ''}</td></tr>`).join('') || UI.empty(8, 'Không có sinh viên còn nợ')}</tbody></table></div></div>`;
      chart('cMonthly', { type: 'bar', data: { labels: r.monthly.map(m => UI.period(m.period)), datasets: [
        { label: 'Phát hành', data: r.monthly.map(m => Number(m.invoiced)), backgroundColor: '#8b7bff', borderRadius: 6 },
        { label: 'Thực thu', data: r.monthly.map(m => Number(m.collected)), backgroundColor: '#12b981', borderRadius: 6 }] },
        options: { plugins: { tooltip: { callbacks: { label: c => `${c.dataset.label}: ${UI.money(c.raw)}` } } }, scales: { y: { beginAtZero: true, ticks: { callback: v => UI.num(v) } } } } });
      chart('cFee', { type: 'pie', data: { labels: Object.keys(r.invoicedByFeeType).map(k => UI.label('fee', k)),
        datasets: [{ data: Object.values(r.invoicedByFeeType).map(Number), backgroundColor: ['#6a5af9', '#f59e0b', '#3b82f6', '#9ca3af'] }] },
        options: { plugins: { legend: { position: 'bottom' }, tooltip: { callbacks: { label: c => `${c.label}: ${UI.money(c.raw)}` } } } } });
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
    } catch (e) { pane.innerHTML = fail(e.message); }
  };

  const renderAvailable = async () => {
    pane.innerHTML = spinner;
    try {
      if (!data.allRooms) data.allRooms = (await Http.get('/api/reports/rooms')).rooms;
      const fetched = await Http.get('/api/reports/available-rooms', { floor: state.aFloor, roomType: state.aType, minFree: state.minFree });
      const kw = state.aQ.toLowerCase();
      const rows = data.available = fetched.filter(x => !kw || x.roomCode.toLowerCase().includes(kw) || (x.roomName || '').toLowerCase().includes(kw));
      pane.innerHTML = `
        <div class="card-x mb-3 d-flex flex-wrap gap-2 align-items-center">
          <div class="input-group" style="max-width:220px"><span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="aQ" class="form-control" aria-label="Tìm mã phòng" placeholder="Mã phòng..." value="${UI.esc(state.aQ)}"></div>
          ${select('aFloor', uniq(data.allRooms.map(x => x.floorNumber)), state.aFloor, 'Tất cả tầng')}
          ${select('aType', uniq(data.allRooms.map(x => x.roomType)), state.aType, 'Tất cả loại phòng')}
          <label class="small fw-semibold ms-2" for="aMin">Còn ít nhất</label><input id="aMin" type="number" min="1" class="form-control" style="width:90px" value="${state.minFree}"><span class="small">chỗ</span>
        </div>
        <div class="card-x"><h3 class="h6 fw-bold">Phòng còn chỗ (${rows.length})</h3>
          <div class="small text-muted mb-2">Không gồm phòng bảo trì hoặc ngừng sử dụng. Phòng "Đang ở" vẫn có thể còn chỗ.</div>
          <div class="table-responsive"><table class="table table-x">
            <thead><tr><th>Mã phòng</th><th>Tên phòng</th><th>Loại</th><th>Tầng</th><th>Sức chứa</th><th>Đang ở</th><th>Còn trống</th><th>Trạng thái</th></tr></thead>
            <tbody>${rows.map(x => `<tr><td class="fw-semibold">${UI.esc(x.roomCode)}</td><td>${UI.esc(x.roomName || '—')}</td><td>${UI.esc(x.roomType || '—')}</td>
              <td>${x.floorNumber ?? '—'}</td><td>${x.capacity}</td><td>${x.occupied}</td><td class="fw-semibold text-success">${x.free}</td>
              <td>${UI.badge('room', x.status)}</td></tr>`).join('') || UI.empty(8, 'Không có phòng nào còn chỗ theo điều kiện lọc')}</tbody></table></div></div>`;
      pane.querySelector('#aFloor').onchange = e => { state.aFloor = e.target.value; renderAvailable(); };
      pane.querySelector('#aType').onchange = e => { state.aType = e.target.value; renderAvailable(); };
      pane.querySelector('#aQ').onchange = e => { state.aQ = e.target.value.trim(); renderAvailable(); };
      pane.querySelector('#aMin').onchange = e => { state.minFree = Math.max(1, Number(e.target.value) || 1); renderAvailable(); };
    } catch (e) { pane.innerHTML = fail(e.message); }
  };

  const exporters = {
    students: () => data.students && UI.csv('thong-ke-sinh-vien.csv', ['Mã SV', 'Họ tên', 'Lớp', 'Khoa', 'Phòng', 'Nhóm'],
      data.students.students.filter(s => !state.group || s.group === state.group).map(s => [s.studentCode, s.fullName, s.className, s.faculty, s.roomCode, UI.label('group', s.group)])),
    rooms: () => data.rooms && UI.csv('thong-ke-phong.csv', ['Phòng', 'Loại', 'Tầng', 'Sức chứa', 'Đang ở', 'Còn trống', 'Trạng thái'],
      data.rooms.rooms.map(x => [x.roomCode, x.roomType, x.floorNumber, x.capacity, x.occupied, x.free, UI.label('room', x.status) + (x.full ? ' (đầy)' : '')])),
    finance: () => data.finance && UI.csv(`cong-no-${state.from}_${state.to}.csv`, ['Hóa đơn', 'Mã SV', 'Sinh viên', 'Kỳ', 'Tổng', 'Đã trả', 'Còn nợ', 'Hạn', 'Quá hạn'],
      data.finance.debtors.map(d => [d.invoiceCode, d.studentCode, d.studentName, d.billingPeriod, d.totalAmount, d.paidAmount, d.remainingAmount, d.dueDate, d.overdue ? 'Có' : 'Không'])),
    available: () => data.available && UI.csv('phong-con-cho.csv', ['Phòng', 'Loại', 'Tầng', 'Sức chứa', 'Đang ở', 'Còn trống'],
      data.available.map(x => [x.roomCode, x.roomType, x.floorNumber, x.capacity, x.occupied, x.free]))
  };
  const renderers = { students: renderStudents, rooms: renderRooms, finance: renderFinance, available: renderAvailable };

  root.querySelector('#btnCsv').onclick = () => exporters[state.tab]();
  root.querySelectorAll('[data-tab]').forEach(btn => btn.onclick = () => {
    root.querySelectorAll('[data-tab]').forEach(b => b.classList.toggle('active', b === btn));
    state.tab = btn.dataset.tab;
    renderers[state.tab]();
  });
  renderStudents();
})();
