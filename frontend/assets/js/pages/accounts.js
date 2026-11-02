(() => {
  if (!Layout.mount('accounts', 'Tài khoản & phân quyền')) return;
  const roles = [{ value: 'admin', label: 'Quản trị viên' }, { value: 'staff', label: 'Nhân viên' }, { value: 'student', label: 'Sinh viên' }];
  CRUD.mount('#content', {
    entity: 'accounts', addLabel: 'Thêm tài khoản', canAdd: true, canEdit: true, canDelete: true,
    columns: [
      { key: 'username', label: 'Tên đăng nhập' }, { key: 'name', label: 'Họ tên' },
      { key: 'role', label: 'Vai trò', render: r => `<span class="badge-s b-${r.role === 'admin' ? 'red' : r.role === 'staff' ? 'blue' : 'green'}">${ROLE_NAME[r.role]}</span>` },
      { key: 'studentId', label: 'Sinh viên liên kết', render: r => r.studentId ? fmt.student(r.studentId) : '—' }
    ],
    fields: [
      { key: 'username', label: 'Tên đăng nhập', required: true }, { key: 'password', label: 'Mật khẩu', required: true },
      { key: 'name', label: 'Họ tên', required: true }, { key: 'role', label: 'Vai trò', type: 'select', options: roles }
    ],
    defaults: () => ({ role: 'student', studentId: null })
  });
})();
