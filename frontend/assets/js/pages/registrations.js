(() => {
  const user = Layout.mount('registrations', 'Đăng ký & phân phòng');
  if (!user) return;
  const isStu = user.role === 'student';
  const today = new Date().toISOString().slice(0, 10);
  const roomOpts = () => API.list('rooms').filter(r => r.status !== 'Bảo trì' && r.occupied < r.capacity)
    .map(r => ({ value: r.id, label: `${r.code} (còn ${r.capacity - r.occupied} chỗ)` }));
  const stuOpts = () => API.list('students').map(s => ({ value: s.id, label: `${s.name} (${s.code})` }));

  const ctl = CRUD.mount('#content', {
    entity: 'registrations', addLabel: 'Đăng ký ở', canAdd: true, canEdit: false, canDelete: !isStu,
    filter: r => !isStu || r.studentId === user.studentId,
    columns: [
      { key: 'studentId', label: 'Sinh viên', render: r => fmt.student(r.studentId) },
      { key: 'roomId', label: 'Phòng', render: r => fmt.room(r.roomId) },
      { key: 'date', label: 'Ngày đăng ký' },
      { key: 'status', label: 'Trạng thái', render: r => fmt.badge(r.status) }
    ],
    fields: [
      ...(isStu ? [] : [{ key: 'studentId', label: 'Sinh viên', type: 'select', options: stuOpts, number: true }]),
      { key: 'roomId', label: 'Phòng muốn ở (chỉ hiện phòng còn chỗ)', type: 'select', options: roomOpts, number: true }
    ],
    defaults: () => ({ studentId: isStu ? user.studentId : null, date: today, status: 'Chờ duyệt' }),
    extraActions: r => (!isStu && r.status === 'Chờ duyệt')
      ? `<button class="btn btn-sm btn-success" data-ok="${r.id}">Duyệt</button> <button class="btn btn-sm btn-outline-danger" data-no="${r.id}">Từ chối</button>` : ''
  });

  document.getElementById('content').addEventListener('click', e => {
    const ok = e.target.closest('[data-ok]'), no = e.target.closest('[data-no]');
    if (!ok && !no) return;
    const reg = API.get('registrations', (ok || no).dataset.ok || (ok || no).dataset.no);
    if (no) { API.save('registrations', { id: reg.id, status: 'Từ chối' }); return ctl.refresh(); }
    const room = API.get('rooms', reg.roomId);
    if (room.occupied >= room.capacity || room.status === 'Bảo trì') return alert('Phòng đã đầy hoặc đang bảo trì!');
    API.save('rooms', { id: room.id, occupied: room.occupied + 1, status: 'Đang ở' });
    API.save('students', { id: reg.studentId, roomId: room.id, status: 'Đang ở' });
    API.save('registrations', { id: reg.id, status: 'Đã duyệt' });
    ctl.refresh();
  });
})();
