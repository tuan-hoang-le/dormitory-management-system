(() => {
  const user = Layout.mount('payments', 'Quản lý thu phí');
  if (!user) return;
  const isStu = user.role === 'student';
  const ctl = CRUD.mount('#content', {
    entity: 'payments', addLabel: 'Tạo khoản phí', canAdd: !isStu, canEdit: !isStu, canDelete: !isStu,
    filter: r => !isStu || r.studentId === user.studentId,
    columns: [
      { key: 'studentId', label: 'Sinh viên', render: r => fmt.student(r.studentId) },
      { key: 'type', label: 'Loại phí' }, { key: 'period', label: 'Kỳ' },
      { key: 'amount', label: 'Số tiền', render: r => `<b>${fmt.money(r.amount)}</b>` },
      { key: 'status', label: 'Trạng thái', render: r => fmt.badge(r.status) }
    ],
    fields: [
      { key: 'studentId', label: 'Sinh viên', type: 'select', number: true, options: () => API.list('students').map(s => ({ value: s.id, label: `${s.name} (${s.code})` })) },
      { key: 'type', label: 'Loại phí', type: 'select', options: ['Tiền phòng', 'Điện', 'Nước', 'Khác'] },
      { key: 'period', label: 'Kỳ (MM/YYYY)', required: true },
      { key: 'amount', label: 'Số tiền (₫)', type: 'number', required: true },
      { key: 'status', label: 'Trạng thái', type: 'select', options: ['Chưa thanh toán', 'Đã thanh toán'] }
    ],
    defaults: () => ({ status: 'Chưa thanh toán' }),
    extraActions: r => (!isStu && r.status === 'Chưa thanh toán') ? `<button class="btn btn-sm btn-success" data-paid="${r.id}">Thu tiền</button>` : ''
  });
  document.getElementById('content').addEventListener('click', e => {
    const b = e.target.closest('[data-paid]');
    if (b) { API.save('payments', { id: Number(b.dataset.paid), status: 'Đã thanh toán' }); ctl.refresh(); }
  });
})();
