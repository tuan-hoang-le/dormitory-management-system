/**
 * BẢNG PHÂN QUYỀN DUY NHẤT của giao diện — khớp 1-1 với kiểm tra ở backend
 * (SecurityConfig, @PreAuthorize, StaffScope, kiểm tra chủ sở hữu trong từng service).
 * Giao diện chỉ dùng bảng này để ẩn/hiện; backend luôn chặn lại nếu gọi sai quyền.
 *
 *  - student : chỉ dữ liệu của chính mình.
 *  - staff   : vận hành hằng ngày, chỉ trong các tòa được giao; thao tác khó đảo ngược phải GỬI ĐỀ XUẤT.
 *  - admin   : GIÁM SÁT toàn hệ thống (chỉ xem nghiệp vụ), DUYỆT đề xuất, giao việc, nhân viên, tài khoản, bảng giá, báo cáo tài chính.
 */
const PERMISSIONS = {
  // Chung
  'dashboard.view':            ['student', 'staff', 'admin'],
  'profile.self':              ['student'],                 // xem, sửa thông tin cá nhân
  'account.changePassword':    ['student', 'staff', 'admin'],
  // Quản lý sinh viên
  'students.view':             ['staff', 'admin'],
  'students.manage':           ['staff'],
  // Quản lý phòng
  'rooms.view':                ['student', 'staff', 'admin'],  // sinh viên: phòng mình / phòng còn chỗ để đăng ký
  'rooms.manage':              ['staff'],                   // chỉ tòa được giao
  'roomTypes.manage':          ['admin'],                   // bảng giá theo loại phòng
  'priority.request':          ['student'],
  'priority.review':           ['staff'],
  'priority.discounts':        ['admin'],
  // Đăng ký & xếp phòng
  'registrations.submit':      ['student'],
  'registrations.view':        ['staff', 'admin'],
  'registrations.review':      ['staff'],                   // duyệt (theo diện ưu tiên), xếp / chuyển / trả phòng
  // Hợp đồng
  'contracts.viewOwn':         ['student'],
  'contracts.viewAll':         ['staff', 'admin'],
  'contracts.request':         ['student'],                 // xin gia hạn / chấm dứt
  'contracts.draft':           ['staff'],                   // lập, sửa nháp, ký, gia hạn
  'contracts.handleRequest':   ['staff'],                   // xử lý yêu cầu của sinh viên
  'contracts.propose':         ['staff'],                   // đề xuất kết thúc / hủy
  'contracts.editActiveFee':   ['admin'],                   // điều chỉnh tiền phòng HĐ đang hiệu lực
  // Thanh toán
  'invoices.viewOwn':          ['student'],
  'billing.view':              ['staff', 'admin'],
  'invoices.payQr':            ['student', 'staff'],
  'invoices.claim':            ['student'],                 // "Tôi đã thanh toán"
  'invoices.confirm':          ['staff'],                   // xác nhận đã nhận tiền VietQR
  'billing.operate':           ['staff'],                   // ghi điện nước, lập hóa đơn, thu tiền, thêm phí
  'invoices.propose':          ['staff'],                   // đề xuất hủy hóa đơn
  'billing.editReading':       ['admin'],                   // sửa chỉ số đã nhập
  'invoices.removeItem':       ['admin'],                   // xóa khoản phí khỏi hóa đơn
  // Thiết bị
  'equipment.viewOwn':         ['student'],
  'equipment.view':            ['staff', 'admin'],
  'equipment.manage':          ['staff'],
  // Vi phạm
  'violations.viewOwn':        ['student'],
  'violations.view':           ['staff', 'admin'],
  'violations.manage':         ['staff'],
  // Sự cố
  'requests.submit':           ['student'],
  'requests.view':             ['staff', 'admin'],
  'requests.handle':           ['staff'],                   // tự nhận việc trong tòa của mình
  'requests.assignOthers':     ['admin'],                   // giao việc / đổi người phụ trách
  // Báo cáo thống kê
  'reports.operational':       ['staff', 'admin'],
  'reports.finance':           ['admin'],
  // Quản trị
  'approvals.submit':          ['staff'],
  'approvals.review':          ['admin'],
  'accounts.manage':           ['admin'],
  'staff.manage':              ['admin']
};

const PERMISSION_GROUPS = [
  ['Chung', ['dashboard.view', 'profile.self', 'account.changePassword']],
  ['Quản lý sinh viên', ['students.view', 'students.manage', 'priority.request', 'priority.review', 'priority.discounts']],
  ['Quản lý phòng', ['rooms.view', 'rooms.manage', 'roomTypes.manage']],
  ['Đăng ký & xếp phòng', ['registrations.submit', 'registrations.view', 'registrations.review']],
  ['Quản lý hợp đồng', ['contracts.viewOwn', 'contracts.viewAll', 'contracts.request', 'contracts.draft', 'contracts.handleRequest', 'contracts.propose', 'contracts.editActiveFee']],
  ['Quản lý thanh toán', ['invoices.viewOwn', 'billing.view', 'invoices.payQr', 'invoices.claim', 'invoices.confirm', 'billing.operate', 'invoices.propose', 'billing.editReading', 'invoices.removeItem']],
  ['Quản lý thiết bị', ['equipment.viewOwn', 'equipment.view', 'equipment.manage']],
  ['Quản lý vi phạm', ['violations.viewOwn', 'violations.view', 'violations.manage']],
  ['Sự cố & sửa chữa', ['requests.submit', 'requests.view', 'requests.handle', 'requests.assignOthers']],
  ['Báo cáo thống kê', ['reports.operational', 'reports.finance']],
  ['Quản trị', ['approvals.submit', 'approvals.review', 'accounts.manage', 'staff.manage']]
];

const PERMISSION_LABELS = {
  'dashboard.view': 'Xem trang tổng quan theo vai trò',
  'profile.self': 'Xem, sửa thông tin cá nhân (liên hệ, quê quán, CCCD)',
  'account.changePassword': 'Đổi mật khẩu của mình',
  'students.view': 'Xem danh sách, hồ sơ sinh viên',
  'students.manage': 'Thêm, sửa, ngừng hồ sơ sinh viên',
  'rooms.view': 'Xem phòng (sinh viên: phòng đang ở hoặc phòng còn chỗ)',
  'rooms.manage': 'Thêm, sửa, đổi trạng thái phòng (chỉ tòa được giao)',
  'roomTypes.manage': 'Cấu hình giá thuê theo loại phòng',
  'priority.request': 'Gửi minh chứng diện ưu tiên của mình',
  'priority.review': 'Kiểm tra minh chứng, xác nhận diện ưu tiên',
  'priority.discounts': 'Cấu hình mức giảm tiền phòng theo diện ưu tiên',
  'registrations.submit': 'Gửi, hủy đăng ký ở ký túc xá',
  'registrations.view': 'Xem danh sách đăng ký, phân phòng',
  'registrations.review': 'Duyệt đăng ký theo diện ưu tiên, xếp / chuyển / trả phòng',
  'contracts.viewOwn': 'Xem hợp đồng của chính mình',
  'contracts.viewAll': 'Xem hợp đồng',
  'contracts.request': 'Xin gia hạn / chấm dứt hợp đồng của mình',
  'contracts.draft': 'Lập, sửa bản nháp, xác nhận ký, gia hạn hợp đồng',
  'contracts.handleRequest': 'Xử lý yêu cầu gia hạn / chấm dứt của sinh viên',
  'contracts.propose': 'Đề xuất kết thúc / hủy hợp đồng để quản trị viên duyệt',
  'contracts.editActiveFee': 'Điều chỉnh tiền phòng hợp đồng đang hiệu lực',
  'invoices.viewOwn': 'Xem hóa đơn, lịch sử thanh toán của chính mình',
  'billing.view': 'Xem hóa đơn, thanh toán, chỉ số điện nước',
  'invoices.payQr': 'Mở mã VietQR để chuyển khoản',
  'invoices.claim': 'Báo đã chuyển khoản ("Tôi đã thanh toán")',
  'invoices.confirm': 'Xác nhận đã nhận tiền chuyển khoản',
  'billing.operate': 'Ghi chỉ số điện nước, lập hóa đơn, thu tiền, thêm phí',
  'invoices.propose': 'Đề xuất hủy hóa đơn để quản trị viên duyệt',
  'billing.editReading': 'Điều chỉnh chỉ số điện nước đã nhập',
  'invoices.removeItem': 'Xóa khoản phí khỏi hóa đơn',
  'equipment.viewOwn': 'Xem thiết bị phòng mình, báo hỏng',
  'equipment.view': 'Xem thiết bị, vật tư',
  'equipment.manage': 'Thêm, sửa, phân bổ, đổi trạng thái thiết bị',
  'violations.viewOwn': 'Tra cứu vi phạm của chính mình',
  'violations.view': 'Xem danh sách vi phạm',
  'violations.manage': 'Ghi nhận, sửa, xử lý vi phạm',
  'requests.submit': 'Gửi, hủy yêu cầu sửa chữa',
  'requests.view': 'Xem yêu cầu sửa chữa',
  'requests.handle': 'Tiếp nhận (tự nhận việc), từ chối, cập nhật, hoàn tất',
  'requests.assignOthers': 'Giao việc / đổi người phụ trách sự cố',
  'reports.operational': 'Báo cáo sinh viên, sử dụng phòng, phòng còn chỗ',
  'reports.finance': 'Báo cáo doanh thu & công nợ',
  'approvals.submit': 'Gửi, rút đề xuất',
  'approvals.review': 'Duyệt / từ chối đề xuất',
  'accounts.manage': 'Quản lý tài khoản, vai trò',
  'staff.manage': 'Quản lý nhân viên: phân tòa, giao việc, khối lượng việc'
};

/** can('contracts.terminate') — vai trò hiện tại có quyền này không. */
function can(permission, role) {
  const r = role || (typeof Auth !== 'undefined' && Auth.user() ? Auth.user().role : null);
  return !!(PERMISSIONS[permission] && PERMISSIONS[permission].includes(r));
}
