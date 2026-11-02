(() => {
  const user = Layout.mount('dashboard', 'Tổng quan');
  if (!user) return;
  const c = document.getElementById('content');
  const rooms = API.list('rooms'), students = API.list('students'), pays = API.list('payments'), reqs = API.list('requests');

  if (user.role === 'student') {
    const me = API.get('students', user.studentId);
    const room = me && API.get('rooms', me.roomId);
    const myPays = pays.filter(p => p.studentId === user.studentId);
    const due = myPays.filter(p => p.status === 'Chưa thanh toán').reduce((s, p) => s + p.amount, 0);
    const contract = API.list('contracts').find(x => x.studentId === user.studentId && x.status === 'Hiệu lực');
    c.innerHTML = `
      <div class="card-x mb-4" style="background:linear-gradient(135deg,#6a5af9,#a06bff);color:#fff">
        <h2 class="h4 fw-bold mb-1">Xin chào, ${user.name} 👋</h2><div>Mã SV: ${me ? me.code : '—'} · Khoa: ${me ? me.faculty : '—'}</div></div>
      <div class="row g-3">
        <div class="col-md-4"><div class="card-x stat"><div class="ico g1"><i class="bi bi-door-open-fill"></i></div><div><div class="num">${room ? room.code : 'Chưa có'}</div><div class="lbl">Phòng đang ở</div></div></div></div>
        <div class="col-md-4"><div class="card-x stat"><div class="ico g2"><i class="bi bi-file-earmark-text-fill"></i></div><div><div class="num fs-5">${contract ? contract.end : '—'}</div><div class="lbl">Hợp đồng hết hạn</div></div></div></div>
        <div class="col-md-4"><div class="card-x stat"><div class="ico g4"><i class="bi bi-cash-coin"></i></div><div><div class="num fs-5">${fmt.money(due)}</div><div class="lbl">Phí chưa thanh toán</div></div></div></div>
      </div>
      <div class="card-x mt-4"><h3 class="h6 fw-bold mb-3">Yêu cầu sửa chữa gần đây</h3>
        ${reqs.filter(r => r.studentId === user.studentId).map(r => `<div class="d-flex justify-content-between border-bottom py-2"><span>${r.title}</span>${fmt.badge(r.status)}</div>`).join('') || '<div class="text-muted">Chưa có yêu cầu</div>'}</div>`;
    return;
  }

  const cap = rooms.reduce((s, r) => s + r.capacity, 0), occ = rooms.reduce((s, r) => s + r.occupied, 0);
  const debt = pays.filter(p => p.status === 'Chưa thanh toán').reduce((s, p) => s + p.amount, 0);
  c.innerHTML = `
    <div class="row g-3">
      <div class="col-sm-6 col-xl-3"><div class="card-x stat"><div class="ico g1"><i class="bi bi-people-fill"></i></div><div><div class="num">${students.length}</div><div class="lbl">Sinh viên</div></div></div></div>
      <div class="col-sm-6 col-xl-3"><div class="card-x stat"><div class="ico g2"><i class="bi bi-door-open-fill"></i></div><div><div class="num">${rooms.filter(r => r.status === 'Trống').length}/${rooms.length}</div><div class="lbl">Phòng trống</div></div></div></div>
      <div class="col-sm-6 col-xl-3"><div class="card-x stat"><div class="ico g3"><i class="bi bi-tools"></i></div><div><div class="num">${reqs.filter(r => r.status !== 'Hoàn thành').length}</div><div class="lbl">Yêu cầu chờ xử lý</div></div></div></div>
      <div class="col-sm-6 col-xl-3"><div class="card-x stat"><div class="ico g4"><i class="bi bi-cash-coin"></i></div><div><div class="num fs-5">${fmt.money(debt)}</div><div class="lbl">Chưa thanh toán</div></div></div></div>
    </div>
    <div class="row g-3 mt-1">
      <div class="col-lg-5"><div class="card-x"><h3 class="h6 fw-bold">Công suất sử dụng</h3><canvas id="chOcc" height="220"></canvas>
        <div class="text-center text-muted small mt-2">${occ}/${cap} chỗ đang sử dụng</div></div></div>
      <div class="col-lg-7"><div class="card-x"><h3 class="h6 fw-bold mb-3">Yêu cầu mới nhất</h3>
        <table class="table table-x"><thead><tr><th>Sinh viên</th><th>Nội dung</th><th>Trạng thái</th></tr></thead><tbody>
        ${reqs.slice(-5).reverse().map(r => `<tr><td>${fmt.student(r.studentId)}</td><td>${r.title}</td><td>${fmt.badge(r.status)}</td></tr>`).join('')}
        </tbody></table></div></div>
    </div>`;
  new Chart(document.getElementById('chOcc'), { type: 'doughnut',
    data: { labels: ['Đang ở', 'Còn trống'], datasets: [{ data: [occ, cap - occ], backgroundColor: ['#6a5af9', '#e3e6f7'], borderWidth: 0 }] },
    options: { cutout: '70%', plugins: { legend: { position: 'bottom' } } } });
})();
