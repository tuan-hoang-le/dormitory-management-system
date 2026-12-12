/**
 * BẢNG PHÂN QUYỀN DUY NHẤT của giao diện — khớp 1-1 với kiểm tra ở backend
 * (SecurityConfig, @PreAuthorize, StaffScope, kiểm tra chủ sở hữu trong từng service).
 * Giao diện chỉ dùng bảng này để ẩn/hiện; backend luôn chặn lại nếu gọi sai quyền.
 *
 *  - student : chỉ dữ liệu của chính mình.
 *  - staff   : vận hành hằng ngày, chỉ trong các tòa được giao; thao tác khó đảo ngược phải GỬI ĐỀ XUẤT.
 *  - admin   : toàn hệ thống, cấu hình, tài khoản, tài chính, DUYỆT đề xuất.
 */
const PERMISSIONS = {
  // Tổng quan
  'dashboard.view':            ['student', 'staff', 'admin'],
  // 4.2 Sinh viên
  'students.view':             ['staff', 'admin'],
  'students.manage':           ['staff', 'admin'],
  'profile.self':              ['student'],
  // 4.3 Phòng
  'rooms.view':                ['student', 'staff', 'admin'],
  'rooms.manage':              ['staff', 'admin'],          // staff: chỉ tòa được giao
  // 4.4 Đăng ký & phân phòng
  'registrations.submit':      ['student'],
  'registrations.review':      ['staff', 'admin'],          // duyệt đăng ký, phân/chuyển/trả phòng
  // 4.5 Hợp đồng
  'contracts.viewOwn':         ['student'],
  'contracts.viewAll':         ['staff', 'admin'],
  'contracts.draft':           ['staff', 'admin'],          // lập, sửa nháp, ký, gia hạn
  'contracts.editActiveFee':   ['admin'],
  'contracts.terminate':       ['admin'],
  'contracts.cancel':          ['admin'],
  'contracts.propose':         ['staff'],                   // đề xuất kết thúc / hủy
  // 4.6 Thu phí
  'invoices.viewOwn':          ['student'],
  'invoices.payQr':            ['student', 'staff', 'admin'],
  'billing.operate':           ['staff', 'admin'],          // ghi điện nước, lập hóa đơn, thu tiền, thêm phí
  'billing.editReading':       ['admin'],
  'invoices.cancel':           ['admin'],
  'invoices.removeItem':       ['admin'],
  'invoices.propose':          ['staff'],                   // đề xuất hủy hóa đơn
  // 4.7 Sự cố
  'requests.submit':           ['student'],
  'requests.handle':           ['staff', 'admin'],          // staff: tự nhận việc trong tòa của mình
  'requests.assignOthers':     ['admin'],
  // 4.8 Báo cáo
  'reports.operational':       ['staff', 'admin'],
  'reports.finance':           ['admin'],
  // Quản trị
  'approvals.submit':          ['staff'],
  'approvals.review':          ['admin'],
  'accounts.manage':           ['admin'],                   // tài khoản, vai trò, giao tòa cho nhân viên
  'staff.manage':              ['admin'],                   // quản lý nhân viên: phân tòa, giao việc, khối lượng việc
  'account.changePassword':    ['student', 'staff', 'admin']
};

const PERMISSION_GROUPS = [
  ['Tổng quan', ['dashboard.view']],
  ['Sinh viên', ['students.view', 'students.manage', 'profile.self']],
  ['Phòng ở', ['rooms.view', 'rooms.manage']],
  ['Đăng ký & phân phòng', ['registrations.submit', 'registrations.review']],
  ['Hợp đồng', ['contracts.viewOwn', 'contracts.viewAll', 'contracts.draft', 'contracts.editActiveFee', 'contracts.terminate', 'contracts.cancel', 'contracts.propose']],
  ['Thu phí', ['invoices.viewOwn', 'invoices.payQr', 'billing.operate', 'billing.editReading', 'invoices.cancel', 'invoices.removeItem', 'invoices.propose']],
  ['Sự cố & yêu cầu', ['requests.submit', 'requests.handle', 'requests.assignOthers']],
  ['Báo cáo', ['reports.operational', 'reports.finance']],
  ['Quản trị', ['approvals.submit', 'approvals.review', 'accounts.manage', 'staff.manage', 'account.changePassword']]
];

const PERMISSION_LABELS = {
  'dashboard.view': 'Xem trang tổng quan theo vai trò',
  'students.view': 'Xem danh sách, hồ sơ sinh viên',
  'students.manage': 'Thêm, sửa, ngừng hồ sơ sinh viên',
  'profile.self': 'Cập nhật thông tin liên hệ của chính mình',
  'rooms.view': 'Xem phòng, chỗ trống',
  'rooms.manage': 'Thêm, sửa, đổi trạng thái phòng (nhân viên: chỉ tòa được giao)',
  'registrations.submit': 'Gửi, hủy đăng ký ở ký túc xá',
  'registrations.review': 'Duyệt đăng ký, phân phòng, chuyển phòng, trả phòng',
  'contracts.viewOwn': 'Xem hợp đồng của chính mình',
  'contracts.viewAll': 'Xem hợp đồng (nhân viên: chỉ tòa được giao)',
  'contracts.draft': 'Lập, sửa bản nháp, xác nhận ký, gia hạn hợp đồng',
  'contracts.editActiveFee': 'Điều chỉnh tiền phòng hợp đồng đang hiệu lực',
  'contracts.terminate': 'Kết thúc hợp đồng trước hạn',
  'contracts.cancel': 'Hủy hợp đồng bản nháp',
  'contracts.propose': 'Gửi đề xuất kết thúc / hủy hợp đồng để quản trị viên duyệt',
  'invoices.viewOwn': 'Xem hóa đơn, lịch sử thanh toán của chính mình',
  'invoices.payQr': 'Xem mã VietQR để chuyển khoản',
  'billing.operate': 'Ghi chỉ số điện nước, lập hóa đơn, ghi nhận thanh toán, thêm phí khác',
  'billing.editReading': 'Sửa chỉ số điện nước đã nhập',
  'invoices.cancel': 'Hủy hóa đơn',
  'invoices.removeItem': 'Xóa khoản phí khỏi hóa đơn',
  'invoices.propose': 'Gửi đề xuất hủy hóa đơn để quản trị viên duyệt',
  'requests.submit': 'Gửi, hủy yêu cầu sửa chữa',
  'requests.handle': 'Tiếp nhận (tự nhận việc), từ chối, cập nhật, hoàn tất yêu cầu',
  'requests.assignOthers': 'Phân công / đổi người phụ trách yêu cầu',
  'reports.operational': 'Báo cáo sinh viên, sử dụng phòng, phòng còn chỗ',
  'reports.finance': 'Báo cáo doanh thu & công nợ',
  'approvals.submit': 'Gửi, rút đề xuất',
  'approvals.review': 'Duyệt / từ chối đề xuất',
  'accounts.manage': 'Quản lý tài khoản, vai trò, giao tòa cho nhân viên',
  'staff.manage': 'Quản lý nhân viên: phân tòa, giao việc, theo dõi khối lượng việc',
  'account.changePassword': 'Đổi mật khẩu của mình'
};

/** can('contracts.terminate') — vai trò hiện tại có quyền này không. */
function can(permission, role) {
  const r = role || (typeof Auth !== 'undefined' && Auth.user() ? Auth.user().role : null);
  return !!(PERMISSIONS[permission] && PERMISSIONS[permission].includes(r));
}
