# FitSlot Booking — Quy ước Dự án cho AI Agent

## 1. Công nghệ & Môi trường chạy
- **Backend**: Java 17+, Spring Boot 3.3.5, Spring Data JPA, MySQL 8 (`fitslot-booking/backend/`, cổng `8080`, chạy bằng `.\gradlew.bat bootRun`).
- **Frontend**: React 18 + Vite 5 (`fitslot-booking/frontend/`, cổng `5173`, proxy `/api` → `http://localhost:8080`, build bằng `npm run build`).
- **Cơ sở dữ liệu**: MySQL 8 (`fitslot_db`), khởi tạo bằng `fitslot-booking/database/init.sql`.
- **Ngày hệ thống**: Cố định `TODAY = 2026-12-22`, đọc từ biến `FITSLOT_TODAY` trong `fitslot-booking/.env` (qua thuộc tính `fitslot.today`). Không dùng `LocalDate.now()` trong nghiệp vụ; luôn gọi `bookingService.getToday()`.

## 2. Quy tắc lập trình kiểm chứng được
1. **Ngôn ngữ & Đặt tên**: Mọi tên tệp, lớp Java, phương thức, biến, đường dẫn API, bảng và cột MySQL mới phải dùng tiếng Anh có nghĩa, đúng quy chuẩn dự án (`camelCase` trong Java/JS, `snake_case` trong MySQL). Nhãn hiển thị trên giao diện giữ tiếng Việt thống nhất với `App.jsx`.
2. **Tương thích CSDL với `init.sql` gốc**:
   - Không chỉnh sửa `fitslot-booking/database/init.sql`.
   - Bảng mới (lịch sử đổi lịch `reschedule_histories`) phải khai báo qua JPA `@Entity` để Hibernate (`spring.jpa.hibernate.ddl-auto=update`) tự động tạo lại sau mỗi lần chạy `init.sql`.
3. **Chuẩn lỗi API**:
   - Mọi lỗi đều trả về JSON `{ "error": "<thông báo rõ ràng>" }` thông qua `ApiException` và `GlobalExceptionHandler`.
   - Mã HTTP: `400` (thiếu/sai dữ liệu hoặc định dạng), `404` (không tìm thấy tài nguyên), `409` (vi phạm trạng thái hoặc quy tắc nghiệp vụ).
4. **Tiền tệ & Làm tròn đến nghìn đồng**:
   - Mọi số tiền là số nguyên VND.
   - Làm tròn đến nghìn đồng theo nguyên tắc nửa lên: phần lẻ `>= 500` làm tròn lên, `< 500` bỏ (VD: `18.500 → 19.000`, `37.000 → 37.000`).
   - Dùng phép toán số nguyên chính xác `((price * percent + 50_000L) / 100_000L) * 1000L` (không chia nguyên trước khi làm tròn, không sai số số thực).
5. **Không viết cứng dữ liệu mẫu**:
   - Tuyệt đối không viết cứng ID HLV, ID buổi tập, ngày, giờ hay giá tiền từ `init.sql` trong logic nghiệp vụ. Mọi phép tính phải đọc từ thực thể CSDL và `getToday()`.
6. **Quy tắc trùng giờ HLV**:
   - Hai buổi cùng HLV trong cùng ngày bị trùng khi `startA < endB && startB < endA` (hai buổi nối tiếp đúng giờ kết thúc không trùng).
   - Chỉ buổi `BOOKED` và `CHECKED_IN` giữ giờ HLV; buổi `CANCELLED` không bao giờ chặn đặt mới hoặc đổi lịch.
   - Khi đổi lịch, phải loại trừ chính buổi đang đổi khỏi kiểm tra trùng giờ.
7. **Toàn vẹn giao dịch (`@Transactional`)**:
   - Thao tác cập nhật đồng thời nhiều bảng (như `rescheduleBooking` vừa cập nhật `bookings` vừa ghi `reschedule_histories`) bắt buộc gắn `@Transactional`.

## 3. Tệp bảo vệ & Giới hạn phạm vi
- **Không được sửa**: `sample-agent.diff`, `fitslot-booking/database/init.sql`, `fitslot-booking/.env` (chỉ sửa `DB_PASSWORD` cục bộ trên máy, không commit).
- **Không được commit lên Git**: `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`.
- **Không làm hỏng API có sẵn**: `GET /api/health`, `GET /api/trainers`, `GET /api/bookings`, `POST /api/bookings`.

## 4. Danh mục kiểm chứng sau mỗi bước
- Bộ test Backend chạy đạt: `.\gradlew.bat test` (trong `fitslot-booking/backend/`).
- Backend khởi động sạch trên `init.sql` gốc: `GET /api/health` trả `{"ok":true,"today":"2026-12-22"}`.
- Gọi thử API thật bằng `curl.exe` cho cả ca thành công và ca lỗi (`400`, `404`, `409`).
- Build Frontend không lỗi: `npm run build` (trong `fitslot-booking/frontend/`).
- Kiểm tra luồng giao diện không lỗi đỏ Console và dữ liệu còn nguyên sau khi tải lại trang.
