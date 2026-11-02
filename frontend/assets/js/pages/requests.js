(() => {
  const user = Layout.mount('requests', 'Sự cố & yêu cầu sửa chữa');
  if (!user) return;
  const isStu = user.role === 'student';
  const today = new Date().toISOString().slice(0, 10);
  const me = isStu ? API.get('students', user.studentId) : null;
  CRUD.mount('#content', {
    entity: 'requests', addLabel: 'Gửi yêu cầu', canAdd: true, canEdit: !isStu, canDelete: !isStu,
    filter: r => !isStu || r.studentId === user.studentId,
    columns: [
      { key: 'date', label: 'Ngày gửi' },
      { key: 'studentId', label: 'Sinh viên', render: r => fmt.student(r.studentId) },
      { key: 'roomId', label: 'Phòng', render: r => fmt.room(r.roomId) },
      { key: 'title', label: 'Tiêu đề' }, { key: 'desc', label: 'Mô tả' },
      { key: 'status', label: 'Trạng thái', render: r => fmt.badge(r.status) }
    ],
    fields: [
      ...(isStu ? [] : [
        { key: 'studentId', label: 'Sinh viên', type: 'select', number: true, options: () => API.list('students').map(s => ({ value: s.id, label: `${s.name} (${s.code})` })) },
        { key: 'roomId', label: 'Phòng', type: 'select', number: true, options: () => API.list('rooms').map(r => ({ value: r.id, label: r.code })) },
        { key: 'status', label: 'Trạng thái xử lý', type: 'select', options: ['Chờ tiếp nhận', 'Đang xử lý', 'Hoàn thành'] }
      ]),
      { key: 'title', label: 'Tiêu đề', required: true },
      { key: 'desc', label: 'Mô tả chi tiết', type: 'textarea' }
    ],
    defaults: () => ({ date: today, status: 'Chờ tiếp nhận', studentId: isStu ? user.studentId : null, roomId: me ? me.roomId : null })
  });
})();
