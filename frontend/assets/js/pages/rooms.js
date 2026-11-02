(() => {
  const user = Layout.mount('rooms', 'Quản lý phòng');
  if (!user) return;
  const staff = user.role !== 'student';
  const sel = a => a.map(v => ({ value: v, label: v }));
  CRUD.mount('#content', {
    entity: 'rooms', addLabel: 'Thêm phòng', canAdd: staff, canEdit: staff, canDelete: staff,
    columns: [
      { key: 'code', label: 'Phòng' }, { key: 'building', label: 'Tòa' }, { key: 'floor', label: 'Tầng' },
      { key: 'capacity', label: 'Sức chứa' },
      { key: 'occupied', label: 'Đang ở', render: r => {
        const p = Math.round(r.occupied / r.capacity * 100);
        return `<div style="min-width:110px"><small>${r.occupied}/${r.capacity}</small><div class="progress" style="height:6px"><div class="progress-bar" style="width:${p}%"></div></div></div>`; } },
      { key: 'price', label: 'Giá/tháng', render: r => fmt.money(r.price) },
      { key: 'status', label: 'Trạng thái', render: r => fmt.badge(r.status) }
    ],
    fields: [
      { key: 'code', label: 'Mã phòng', required: true }, { key: 'building', label: 'Tòa nhà', required: true },
      { key: 'floor', label: 'Tầng', type: 'number', required: true }, { key: 'capacity', label: 'Sức chứa', type: 'number', required: true },
      { key: 'price', label: 'Giá/tháng (₫)', type: 'number', required: true },
      { key: 'status', label: 'Trạng thái', type: 'select', options: sel(['Trống', 'Đang ở', 'Bảo trì']) }
    ],
    defaults: () => ({ occupied: 0, status: 'Trống' })
  });
})();
