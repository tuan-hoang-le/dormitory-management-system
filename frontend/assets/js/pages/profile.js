(() => {
  const user = Layout.mount('profile', 'Thông tin cá nhân');
  if (!user) return;
  const root = document.getElementById('content');
  const info = (label, value, col = 4) => `<div class="col-md-${col}"><div class="small text-muted">${label}</div><div class="fw-semibold">${value || '—'}</div></div>`;

  let requests = [];
  let discounts = [];

  const priorityHtml = s => {
    const percent = (discounts.find(d => d.priorityGroup === s.priorityGroup) || {}).percent;
    const last = requests[0];
    const pending = last && last.status === 'PENDING';
    const proven = requests.some(r => r.status === 'APPROVED' && r.priorityGroup === s.priorityGroup);
    const current = s.priorityLabel
      ? `<div class="fw-semibold">${UI.esc(s.priorityLabel)}</div>${!proven ? '<div class="small text-danger">Chưa có minh chứng được xác nhận nên chưa được giảm tiền phòng</div>' : percent ? `<div class="small text-success">Được giảm ${percent}% tiền phòng khi lập hóa đơn</div>` : ''}`
      : '<div class="text-muted">Chưa có diện ưu tiên được xác nhận</div>';
    const request = last && (last.status !== 'APPROVED' || last.priorityGroup === s.priorityGroup) ? `<div class="border rounded p-3 mt-2 small">
        <div class="d-flex flex-wrap justify-content-between gap-2 mb-1"><b>${UI.esc(last.priorityLabel)}</b>${Priority.badge(last.status)}</div>
        <div class="text-break">${Priority.fileLink(last)} <span class="text-muted">· gửi ${UI.datetime(last.createdAt)}</span></div>
        ${last.status === 'REJECTED' ? `<div class="text-danger mt-1">Lý do: ${UI.esc(last.handleNote)}</div>` : ''}
        ${pending ? `<div class="text-muted mt-1">Diện này có hiệu lực sau khi nhân viên kiểm tra minh chứng.</div>
          <button class="btn btn-sm btn-outline-danger mt-2" id="btnWithdrawProof" data-id="${last.id}">Rút để gửi lại</button>` : ''}
      </div>` : '';
    return `${current}${request}
      ${pending ? '' : `<button class="btn btn-sm btn-outline-primary mt-2" id="btnProof"><i class="bi bi-upload me-1"></i>${proven ? 'Xin đổi sang diện khác' : 'Gửi minh chứng diện ưu tiên'}</button>`}
      <div class="small text-muted mt-2">Diện ưu tiên được xét chỗ ở trước và giảm tiền phòng theo mức của ban quản lý. Cần ảnh hoặc file PDF minh chứng để nhân viên xác nhận.</div>`;
  };

  const render = s => {
    root.innerHTML = `
      <div class="card-x mb-3">
        <div class="d-flex flex-wrap justify-content-between align-items-start gap-3 mb-3">
          <div class="d-flex align-items-center gap-3">
            <div class="avatar" style="width:64px;height:64px;font-size:1.6rem">${UI.esc(s.fullName.trim().split(' ').pop()[0] || '?')}</div>
            <div><div class="fs-4 fw-bold">${UI.esc(s.fullName)}</div>
              <div class="text-muted">${UI.esc(s.studentCode)}${s.className ? ' · Lớp ' + UI.esc(s.className) : ''}${s.faculty ? ' · ' + UI.esc(s.faculty) : ''}</div>
              <div class="mt-1">${UI.badge('studentStatus', s.status)} ${priorityBadge(s.priorityGroup, s.priorityLabel)}</div></div>
          </div>
          <div class="d-flex flex-wrap gap-2">
            <button class="btn btn-outline-secondary" id="btnPw"><i class="bi bi-key me-1"></i>Đổi mật khẩu</button>
            <button class="btn btn-primary" id="btnEdit"><i class="bi bi-pencil-square me-1"></i>Cập nhật thông tin</button>
          </div>
        </div>
        <h6 class="fw-bold mt-2">Thông tin cá nhân</h6>
        <div class="row g-3 mb-3">
          ${info('Ngày sinh', UI.date(s.dateOfBirth))}
          ${info('Giới tính', UI.esc(s.gender))}
          ${info('Dân tộc', UI.esc(s.ethnicity))}
          ${info('Số CMND/CCCD', UI.esc(s.idNumber))}
          ${info('Quê quán', UI.esc(s.hometown), 8)}
          ${info('Địa chỉ thường trú', UI.esc(s.address), 12)}
        </div>
        <h6 class="fw-bold">Liên hệ</h6>
        <div class="row g-3 mb-3">
          ${info('Số điện thoại', UI.esc(s.phoneNumber))}
          ${info('Email', UI.esc(s.email), 8)}
        </div>
        <h6 class="fw-bold">Diện ưu tiên</h6>
        <div class="mb-3">${priorityHtml(s)}</div>
        <h6 class="fw-bold">Cư trú</h6>
        <div class="row g-3">
          ${info('Phòng đang ở', s.roomCode ? `<a href="rooms.html">${UI.esc(s.roomCode)}</a>` : 'Chưa có phòng')}
          ${info('Ngày vào ở', UI.date(s.checkInDate))}
          ${info('Tài khoản', UI.esc(s.username))}
        </div>
      </div>`;
    root.querySelector('#btnPw').onclick = () => Layout.changePassword();
    root.querySelector('#btnEdit').onclick = () => openEdit(s);
    const send = root.querySelector('#btnProof');
    if (send) send.onclick = () => Priority.submit(requests[0] ? requests[0].priorityGroup : s.priorityGroup, discounts, load);
    const withdraw = root.querySelector('#btnWithdrawProof');
    if (withdraw) withdraw.onclick = async () => {
      withdraw.disabled = true;
      try { await Http.del(`/api/priority-requests/${withdraw.dataset.id}`); UI.toast('Đã rút minh chứng'); } catch (e) { UI.toast(e.message, 'error'); }
      load();
    };
  };

  const openEdit = s => UI.modal({
    title: 'Cập nhật thông tin cá nhân', submitText: 'Lưu', size: 'modal-lg',
    body: `<div class="row g-3">
      <div class="col-12 small text-muted">Mã SV, họ tên, ngày sinh, lớp, khoa do ban quản lý cập nhật. Bạn có thể sửa thông tin liên hệ và lý lịch dưới đây.</div>
      ${UI.field('Số điện thoại', `<input name="phoneNumber" class="form-control" maxlength="20" value="${UI.esc(s.phoneNumber || '')}">`, 6)}
      ${UI.field('Email', `<input name="email" type="email" class="form-control" maxlength="100" value="${UI.esc(s.email || '')}">`, 6)}
      ${UI.field('Địa chỉ thường trú', `<input name="address" class="form-control" maxlength="255" value="${UI.esc(s.address || '')}">`, 12)}
      ${UI.field('Quê quán', `<input name="hometown" class="form-control" maxlength="255" value="${UI.esc(s.hometown || '')}">`, 6)}
      ${UI.field('Dân tộc', `<input name="ethnicity" class="form-control" maxlength="50" value="${UI.esc(s.ethnicity || '')}">`, 3)}
      ${UI.field('Số CMND/CCCD', `<input name="idNumber" class="form-control" pattern="\\d{9}|\\d{12}" maxlength="12" value="${UI.esc(s.idNumber || '')}">`, 3)}
    </div>`,
    onSubmit: async d => {
      const updated = await Http.put('/api/students/me', {
        phoneNumber: d.phoneNumber || null, email: d.email || null, address: d.address || null,
        hometown: d.hometown || null, ethnicity: d.ethnicity || null, idNumber: d.idNumber || null
      });
      UI.toast('Đã cập nhật thông tin cá nhân');
      render(updated);
    }
  });

  root.innerHTML = '<div class="text-center text-muted py-5"><span class="spinner-border spinner-border-sm me-2"></span>Đang tải...</div>';
  const load = async () => {
    try {
      const [student, sent, levels] = await Promise.all([Http.get('/api/students/me'), Http.get('/api/priority-requests'), Http.get('/api/priority-discounts')]);
      requests = sent;
      discounts = levels;
      render(student);
    } catch (e) { root.innerHTML = `<div class="alert alert-danger">${UI.esc(e.message)}</div>`; }
  };
  load();
  window.addEventListener('ktx:data-changed', load);
})();
