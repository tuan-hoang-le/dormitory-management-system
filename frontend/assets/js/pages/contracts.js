(() => {
  const user = Layout.mount('contracts', 'Quản lý hợp đồng');
  if (!user) return;
  const isStu = user.role === 'student';
  const today = new Date().toISOString().slice(0, 10);
  CRUD.mount('#content', {
    entity: 'contracts', addLabel: 'Tạo hợp đồng', canAdd: !isStu, canEdit: !isStu, canDelete: !isStu,
    filter: r => !isStu || r.studentId === user.studentId,
    columns: [
      { key: 'id', label: 'Số HĐ', render: r => 'HD' + String(r.id).padStart(4, '0') },
      { key: 'studentId', label: 'Sinh viên', render: r => fmt.student(r.studentId) },
      { key: 'roomId', label: 'Phòng', render: r => fmt.room(r.roomId) },
      { key: 'start', label: 'Bắt đầu' }, { key: 'end', label: 'Kết thúc' },
      { key: 'left', label: 'Còn lại', render: r => {
        const d = Math.ceil((new Date(r.end) - new Date(today)) / 864e5);
        return d < 0 ? '<span class="text-muted">Đã hết hạn</span>' : `<span class="${d < 30 ? 'text-danger fw-semibold' : ''}">${d} ngày</span>`; } },
      { key: 'status', label: 'Trạng thái', render: r => fmt.badge(r.status) }
    ],
    fields: [
      { key: 'studentId', label: 'Sinh viên', type: 'select', number: true, options: () => API.list('students').map(s => ({ value: s.id, label: `${s.name} (${s.code})` })) },
      { key: 'roomId', label: 'Phòng', type: 'select', number: true, options: () => API.list('rooms').map(r => ({ value: r.id, label: r.code })) },
      { key: 'start', label: 'Ngày bắt đầu', type: 'date', required: true }, { key: 'end', label: 'Ngày kết thúc', type: 'date', required: true },
      { key: 'status', label: 'Trạng thái', type: 'select', options: ['Hiệu lực', 'Hết hạn', 'Đã hủy'] }
    ],
    defaults: () => ({ status: 'Hiệu lực', start: today })
  });
})();
