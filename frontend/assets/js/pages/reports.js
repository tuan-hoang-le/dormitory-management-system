(() => {
  if (!Layout.mount('reports', 'Thống kê & báo cáo')) return;
  const rooms = API.list('rooms'), students = API.list('students'), pays = API.list('payments');
  const paid = pays.filter(p => p.status === 'Đã thanh toán').reduce((s, p) => s + p.amount, 0);
  const debt = pays.filter(p => p.status !== 'Đã thanh toán').reduce((s, p) => s + p.amount, 0);
  const count = k => rooms.filter(r => r.status === k).length;
  const byType = {}; pays.forEach(p => byType[p.type] = (byType[p.type] || 0) + p.amount);
  const free = rooms.filter(r => r.occupied < r.capacity && r.status !== 'Bảo trì');

  document.getElementById('content').innerHTML = `
    <div class="row g-3">
      <div class="col-md-3"><div class="card-x stat"><div class="ico g1"><i class="bi bi-people-fill"></i></div><div><div class="num">${students.length}</div><div class="lbl">Tổng sinh viên</div></div></div></div>
      <div class="col-md-3"><div class="card-x stat"><div class="ico g2"><i class="bi bi-house-check-fill"></i></div><div><div class="num">${students.filter(s => s.status === 'Đang ở').length}</div><div class="lbl">Đang ở KTX</div></div></div></div>
      <div class="col-md-3"><div class="card-x stat"><div class="ico g3"><i class="bi bi-graph-up-arrow"></i></div><div><div class="num fs-5">${fmt.money(paid)}</div><div class="lbl">Doanh thu</div></div></div></div>
      <div class="col-md-3"><div class="card-x stat"><div class="ico g4"><i class="bi bi-exclamation-circle-fill"></i></div><div><div class="num fs-5">${fmt.money(debt)}</div><div class="lbl">Chưa thanh toán</div></div></div></div>
    </div>
    <div class="row g-3 mt-1">
      <div class="col-lg-6"><div class="card-x"><h3 class="h6 fw-bold">Tình trạng phòng</h3><canvas id="c1" height="200"></canvas></div></div>
      <div class="col-lg-6"><div class="card-x"><h3 class="h6 fw-bold">Doanh thu theo loại phí</h3><canvas id="c2" height="200"></canvas></div></div>
    </div>
    <div class="card-x mt-3"><div class="d-flex justify-content-between"><h3 class="h6 fw-bold">Danh sách phòng còn trống</h3>
      <button class="btn btn-sm btn-outline-primary" onclick="window.print()"><i class="bi bi-printer me-1"></i>In báo cáo</button></div>
      <table class="table table-x"><thead><tr><th>Phòng</th><th>Tòa</th><th>Còn chỗ</th><th>Giá</th></tr></thead><tbody>
      ${free.map(r => `<tr><td>${r.code}</td><td>${r.building}</td><td>${r.capacity - r.occupied}</td><td>${fmt.money(r.price)}</td></tr>`).join('')}</tbody></table></div>`;

  new Chart(c1, { type: 'pie', data: { labels: ['Trống', 'Đang ở', 'Bảo trì'], datasets: [{ data: [count('Trống'), count('Đang ở'), count('Bảo trì')], backgroundColor: ['#12b981', '#6a5af9', '#f59e0b'] }] }, options: { plugins: { legend: { position: 'bottom' } } } });
  new Chart(c2, { type: 'bar', data: { labels: Object.keys(byType), datasets: [{ label: '₫', data: Object.values(byType), backgroundColor: '#8b7bff', borderRadius: 8 }] }, options: { plugins: { legend: { display: false } } } });
})();
