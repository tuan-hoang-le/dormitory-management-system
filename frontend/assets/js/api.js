/**
 * Lớp dữ liệu tạm (mock) dùng localStorage.
 * Khi backend Spring Boot sẵn sàng: thay thân các hàm của `API`
 * bằng fetch('/api/<entity>') (RESTful) - giữ nguyên chữ ký hàm.
 */
const SEED = {
  students: [
    { id: 1, code: 'SV001', name: 'Nguyễn Văn An', gender: 'Nam', dob: '2004-03-12', phone: '0901234567', email: 'an@student.edu.vn', faculty: 'CNTT', roomId: 1, status: 'Đang ở' },
    { id: 2, code: 'SV002', name: 'Trần Thị Bình', gender: 'Nữ', dob: '2004-07-21', phone: '0912345678', email: 'binh@student.edu.vn', faculty: 'Kinh tế', roomId: 3, status: 'Đang ở' },
    { id: 3, code: 'SV003', name: 'Lê Hoàng Cường', gender: 'Nam', dob: '2003-11-02', phone: '0923456789', email: 'cuong@student.edu.vn', faculty: 'Cơ khí', roomId: 1, status: 'Đang ở' },
    { id: 4, code: 'SV004', name: 'Phạm Minh Dũng', gender: 'Nam', dob: '2005-01-30', phone: '0934567890', email: 'dung@student.edu.vn', faculty: 'CNTT', roomId: null, status: 'Chưa ở' },
    { id: 5, code: 'SV005', name: 'Võ Thu Hà', gender: 'Nữ', dob: '2004-09-09', phone: '0945678901', email: 'ha@student.edu.vn', faculty: 'Ngoại ngữ', roomId: 3, status: 'Đang ở' }
  ],
  rooms: [
    { id: 1, code: 'A101', building: 'A', floor: 1, capacity: 4, occupied: 2, price: 600000, status: 'Đang ở' },
    { id: 2, code: 'A102', building: 'A', floor: 1, capacity: 4, occupied: 0, price: 600000, status: 'Trống' },
    { id: 3, code: 'B201', building: 'B', floor: 2, capacity: 6, occupied: 2, price: 450000, status: 'Đang ở' },
    { id: 4, code: 'B202', building: 'B', floor: 2, capacity: 6, occupied: 0, price: 450000, status: 'Bảo trì' },
    { id: 5, code: 'C301', building: 'C', floor: 3, capacity: 2, occupied: 0, price: 900000, status: 'Trống' }
  ],
  registrations: [
    { id: 1, studentId: 4, roomId: 2, date: '2026-10-05', status: 'Chờ duyệt' },
    { id: 2, studentId: 1, roomId: 1, date: '2026-08-20', status: 'Đã duyệt' }
  ],
  contracts: [
    { id: 1, studentId: 1, roomId: 1, start: '2026-09-01', end: '2027-06-30', status: 'Hiệu lực' },
    { id: 2, studentId: 2, roomId: 3, start: '2026-09-01', end: '2027-06-30', status: 'Hiệu lực' },
    { id: 3, studentId: 3, roomId: 1, start: '2025-09-01', end: '2026-06-30', status: 'Hết hạn' }
  ],
  payments: [
    { id: 1, studentId: 1, type: 'Tiền phòng', period: '10/2026', amount: 600000, status: 'Chưa thanh toán' },
    { id: 2, studentId: 1, type: 'Điện', period: '09/2026', amount: 120000, status: 'Đã thanh toán' },
    { id: 3, studentId: 2, type: 'Tiền phòng', period: '10/2026', amount: 450000, status: 'Đã thanh toán' },
    { id: 4, studentId: 2, type: 'Nước', period: '09/2026', amount: 60000, status: 'Chưa thanh toán' },
    { id: 5, studentId: 3, type: 'Tiền phòng', period: '10/2026', amount: 600000, status: 'Đã thanh toán' }
  ],
  requests: [
    { id: 1, studentId: 1, roomId: 1, title: 'Hỏng bóng đèn', desc: 'Đèn phòng không sáng', date: '2026-10-08', status: 'Chờ tiếp nhận' },
    { id: 2, studentId: 2, roomId: 3, title: 'Rò rỉ nước nhà vệ sinh', desc: 'Vòi nước bị rò', date: '2026-10-01', status: 'Đang xử lý' }
  ],
  accounts: [
    { id: 1, username: 'admin', password: '123456', name: 'Quản trị viên', role: 'admin', studentId: null },
    { id: 2, username: 'staff', password: '123456', name: 'Nhân viên KTX', role: 'staff', studentId: null },
    { id: 3, username: 'sv001', password: '123456', name: 'Nguyễn Văn An', role: 'student', studentId: 1 }
  ]
};

const API = {
  _load(e) {
    const k = 'ktx_' + e;
    if (!localStorage.getItem(k)) localStorage.setItem(k, JSON.stringify(SEED[e] || []));
    return JSON.parse(localStorage.getItem(k));
  },
  _save(e, rows) { localStorage.setItem('ktx_' + e, JSON.stringify(rows)); },
  list(e) { return this._load(e); },
  get(e, id) { return this._load(e).find(r => r.id == id); },
  save(e, obj) {
    const rows = this._load(e);
    if (obj.id) { const i = rows.findIndex(r => r.id == obj.id); rows[i] = { ...rows[i], ...obj }; }
    else { obj.id = rows.reduce((m, r) => Math.max(m, r.id), 0) + 1; rows.push(obj); }
    this._save(e, rows);
    return obj;
  },
  remove(e, id) { this._save(e, this._load(e).filter(r => r.id != id)); },
  reset() { Object.keys(SEED).forEach(e => localStorage.removeItem('ktx_' + e)); }
};

const fmt = {
  money: n => Number(n || 0).toLocaleString('vi-VN') + ' ₫',
  student: id => { const s = API.get('students', id); return s ? `${s.name} (${s.code})` : '—'; },
  room: id => { const r = API.get('rooms', id); return r ? r.code : '—'; },
  badge(text) {
    const map = { 'Đã thanh toán': 'green', 'Chưa thanh toán': 'red', 'Đang ở': 'blue', 'Trống': 'green', 'Bảo trì': 'yellow',
      'Chờ duyệt': 'yellow', 'Đã duyệt': 'green', 'Từ chối': 'red', 'Hiệu lực': 'green', 'Hết hạn': 'gray', 'Đã hủy': 'red',
      'Chờ tiếp nhận': 'yellow', 'Đang xử lý': 'blue', 'Hoàn thành': 'green', 'Chưa ở': 'gray' };
    return `<span class="badge-s b-${map[text] || 'gray'}">${text ?? ''}</span>`;
  }
};
