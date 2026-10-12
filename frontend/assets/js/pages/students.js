(() => {
  if (!Layout.mount('students', 'Quản lý sinh viên')) return;
  const sel = (a) => a.map(v => ({ value: v, label: v }));
  CRUD.mount('#content', {
    entity: 'students', addLabel: 'Thêm sinh viên', canAdd: true, canEdit: true, canDelete: true,
    columns: [
      { key: 'code', label: 'Mã SV' }, { key: 'name', label: 'Họ tên' }, { key: 'gender', label: 'Giới tính' },
      { key: 'faculty', label: 'Khoa' }, { key: 'phone', label: 'SĐT' },
      { key: 'roomId', label: 'Phòng', render: r => fmt.room(r.roomId) },
      { key: 'status', label: 'Trạng thái', render: r => fmt.badge(r.status) }
    ],
    fields: [
      { key: 'code', label: 'Mã sinh viên', required: true }, { key: 'name', label: 'Họ và tên', required: true },
      { key: 'gender', label: 'Giới tính', type: 'select', options: sel(['Nam', 'Nữ']) },
      { key: 'dob', label: 'Ngày sinh', type: 'date' }, { key: 'phone', label: 'Số điện thoại' },
      { key: 'email', label: 'Email', type: 'email' }, { key: 'faculty', label: 'Khoa' },
      { key: 'status', label: 'Trạng thái', type: 'select', options: sel(['Đang ở', 'Chưa ở']) }
    ],
    defaults: () => ({ roomId: null, status: 'Chưa ở', gender: 'Nam' })
  });
})();
