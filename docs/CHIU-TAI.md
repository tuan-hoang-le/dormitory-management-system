# Chịu tải: 1.000 – 2.000 người dùng đồng thời

Đo ngày 12/12/2026 bằng `node tools/load-test.mjs <số người dùng>`: backend chạy `mvnw spring-boot:run`,
MySQL (MariaDB 10.4 của XAMPP), **cùng một máy Windows 12 nhân với công cụ đo** (máy đo và máy chủ tranh CPU,
nên số thật trên máy chủ riêng sẽ tốt hơn).

## Kết quả

| Kịch bản | Request | Lỗi | p50 | p99 | Thông lượng |
|---|---:|---:|---:|---:|---:|
| 1.000 phiên đăng nhập (200 song song) | 1.000 | **0** | 3,1 s | 4,4 s | 62 req/s |
| 1.000 request Tổng quan **cùng một lúc** | 1.000 | **0** | 3,4 s | 3,9 s | 248 req/s |
| 1.000 người × 5 trang song song | 5.000 | **0** | 1,4 s | 3,2 s | 557 req/s |
| 2.000 phiên đăng nhập (200 song song) | 2.000 | **0** | 3,3 s | 5,0 s | 58 req/s |
| 2.000 người × 5 trang song song | 10.000 | **0** | 2,7 s | 4,5 s | 637 req/s |

**Không có request nào bị lỗi hay bị từ chối** ở cả 1.000 và 2.000 người dùng đồng thời — hệ thống không sập;
khi quá tải, request xếp hàng chờ (hàng đợi Tomcat 1.000 kết nối, pool database chờ tối đa 10 giây) thay vì lỗi.

Đo riêng từng request (không tranh chấp): 1–9 ms; 100 request song song đạt 600–1.200 req/s.
Một API gần như rỗng (`/api/auth/me`) cũng mất ~3 s khi 2.000 kết nối mở **cùng một khoảnh khắc**, nên độ trễ
lúc bùng nổ chủ yếu do mở 2.000 kết nối TCP cùng lúc trên một máy, không phải do logic nghiệp vụ.

## Thực tế nghĩa là gì

- 2.000 sinh viên **đang dùng** hệ thống, mỗi người thao tác khoảng 10 giây một lần ≈ 200 req/s — dưới mức ~600 req/s đo được.
- Đăng nhập là bước tốn nhất (BCrypt, cố ý chậm để chống dò mật khẩu): ~60 lượt/giây/máy.
  2.000 sinh viên đăng nhập **trong cùng một phút** vẫn được phục vụ hết, chậm nhất vài chục giây.
  Phiên đăng nhập giữ 4 giờ nên không phải đăng nhập lại liên tục.

## Đã tối ưu

| Điểm nghẽn | Cách xử lý |
|---|---|
| Hàng đợi kết nối mặc định nhỏ | `server.tomcat.accept-count=1000`, 200 luồng xử lý |
| Pool database 10 kết nối, lỗi ngay khi hết | 30 kết nối, chờ tối đa 10 s (`DB_POOL_SIZE`) |
| Truy vấn N+1 khi danh sách lớn | `hibernate.default_batch_fetch_size=100` |
| Phạm vi tòa của nhân viên truy vấn lặp lại trong một request | Lưu tạm theo request trong `StaffScope` |
| Tổng quan của nhân viên/quản trị tính lại toàn bộ thống kê mỗi lần mở | Lưu đệm 15 giây theo (vai trò, khu phụ trách); phần riêng của từng người vẫn tính mới |
| Phản hồi JSON/HTML lớn | Nén gzip; file tĩnh dùng ETag/304 |
| Dò mật khẩu làm tốn CPU | Khóa tạm 5 phút sau 5 lần sai |

## Khi cần nhiều hơn

- Chạy bản đóng gói (`mvnw package` rồi `java -jar`) trên máy chủ riêng, tách MySQL sang máy khác.
- Chạy nhiều bản backend sau một bộ cân bằng tải: cần chuyển phiên đăng nhập sang Spring Session (JDBC/Redis),
  vì hiện phiên lưu trong bộ nhớ của một máy.
- Danh sách quản trị (hóa đơn, hợp đồng) hiện trả toàn bộ bản ghi trong phạm vi; khi dữ liệu lên hàng chục nghìn dòng nên thêm phân trang.
