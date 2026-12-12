(() => {
  const user = Layout.mount('permissions', 'Quyền của tôi');
  if (!user) return;
  const roles = ['student', 'staff', 'admin'];
  const mark = (perm, role) => can(perm, role)
    ? '<i class="bi bi-check-circle-fill text-success"></i>'
    : '<i class="bi bi-dash text-muted"></i>';
  const scope = user.role === 'staff'
    ? (user.buildings && user.buildings.length ? `Bạn phụ trách <b>tòa ${UI.esc(user.buildings.join(', '))}</b>: chỉ thấy và thao tác phòng, hợp đồng, hóa đơn, điện nước, sự cố thuộc các tòa này.` : 'Bạn chưa được giao tòa cụ thể nên phụ trách <b>tất cả các tòa</b>.')
    : user.role === 'student' ? 'Bạn chỉ xem và thao tác trên dữ liệu của chính mình.' : 'Bạn có quyền trên toàn hệ thống và là người duyệt các đề xuất của nhân viên.';
  const summary = {
    student: ['Sinh viên', 'Dữ liệu của chính mình: đăng ký ở, hợp đồng, hóa đơn (trả bằng VietQR), báo sự cố.'],
    staff: ['Nhân viên', 'Vận hành hằng ngày trong các tòa được giao. Thao tác khó đảo ngược (kết thúc/hủy hợp đồng, hủy hóa đơn) phải gửi đề xuất.'],
    admin: ['Quản trị viên', 'Toàn hệ thống: tài khoản, giao tòa cho nhân viên, báo cáo tài chính, duyệt đề xuất, các thao tác nhạy cảm.']
  };
  document.getElementById('content').innerHTML = `
    <div class="alert alert-info"><i class="bi bi-person-badge me-2"></i>Vai trò của bạn: <b>${ROLE_NAME[user.role]}</b>. ${scope}</div>
    <div class="row g-3 mb-3">${roles.map(r => `<div class="col-md-4"><div class="card-x h-100 ${r === user.role ? 'border border-primary' : ''}">
      <div class="fw-bold mb-1">${summary[r][0]}${r === user.role ? ' <span class="badge bg-primary ms-1">Bạn</span>' : ''}</div>
      <div class="small text-muted">${summary[r][1]}</div></div></div>`).join('')}</div>
    <div class="card-x"><div class="table-responsive"><table class="table align-middle mb-0">
      <thead><tr><th>Chức năng</th>${roles.map(r => `<th class="text-center ${r === user.role ? 'text-primary' : ''}">${ROLE_NAME[r]}</th>`).join('')}</tr></thead>
      <tbody>${PERMISSION_GROUPS.map(([group, perms]) => `
        <tr class="table-light"><td colspan="4" class="fw-semibold small text-uppercase">${UI.esc(group)}</td></tr>
        ${perms.map(p => `<tr><td>${UI.esc(PERMISSION_LABELS[p])}</td>${roles.map(r => `<td class="text-center ${r === user.role ? 'bg-primary-subtle' : ''}">${mark(p, r)}</td>`).join('')}</tr>`).join('')}`).join('')}
      </tbody></table></div></div>`;
})();
