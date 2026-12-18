# FitSlot Booking — Kế hoạch Triển khai Từng Bước

## Bước 1: Thiết lập tài liệu quy ước, đặc tả và kế hoạch (Mục 4.5)
- **Mục tiêu**: Chốt đầy đủ quy ước dự án, đặc tả chi tiết (gồm trường hợp biên, phạm vi không làm và quyết định tự chọn về học viên vắng mặt) và kế hoạch kiểm chứng trước khi sửa mã nguồn.
- **Tệp tạo mới**: `AGENTS.md`, `docs/spec.md`, `docs/plan.md`.
- **Cách kiểm chứng**: Đối chiếu từng ý trong `docs/spec.md` với yêu cầu mục 3 và mục 4.1–4.5 của đề bài số 03; xác nhận không bỏ sót mã lỗi (`400`, `404`, `409`), biên thời gian và quy tắc làm tròn.

---

## Bước 2: Hoàn thiện mục 4.1 — Sửa thứ tự danh sách, lọc loại lớp và Check-in (Backend)
- **Mục tiêu**: Sửa lỗi sắp xếp ở `BookingRepository`, thêm tham số `category` cho `GET /api/bookings`, thêm `POST /api/bookings/{id}/check-in`.
- **Tệp sửa**:
  - `fitslot-booking/backend/src/main/java/com/fitslot/repository/BookingRepository.java`
  - `fitslot-booking/backend/src/main/java/com/fitslot/service/BookingService.java`
  - `fitslot-booking/backend/src/main/java/com/fitslot/controller/BookingController.java`
- **Cách kiểm chứng**:
  - Chạy `GET /api/bookings`: kiểm tra `#18` (`2026-11-12`) đứng đầu, `#12` (`2026-12-23`) đứng đúng vị trí theo ngày.
  - Chạy `GET /api/bookings?category=YOGA&status=BOOKED`: chỉ trả buổi YOGA đang BOOKED theo đúng thứ tự.
  - Chạy `GET /api/bookings?category=INVALID`: trả `400`.
  - Chạy `POST /api/bookings/1/check-in` (`2026-12-22 == TODAY`): trả `200`, `status = CHECKED_IN`.
  - Chạy check-in lại `#1` -> `409`; check-in `#2` (khác ngày) -> `409`; check-in `#999` -> `404`.

---

## Bước 3: Hoàn thiện mục 4.2 — Đổi lịch có tính phí và lưu lịch sử MySQL (Backend)
- **Mục tiêu**: Tạo entity & repository lịch sử đổi lịch `reschedule_histories`, triển khai `POST /api/bookings/{id}/reschedule` và `GET /api/bookings/{id}` với đầy đủ quy tắc phí, làm tròn, giới hạn 2 lần, hạn 7 ngày và chống trùng giờ (bỏ qua `CANCELLED`).
- **Tệp tạo/sửa**:
  - `fitslot-booking/backend/src/main/java/com/fitslot/model/RescheduleHistory.java`
  - `fitslot-booking/backend/src/main/java/com/fitslot/repository/RescheduleHistoryRepository.java`
  - `fitslot-booking/backend/src/main/java/com/fitslot/dto/RescheduleBookingRequest.java`
  - `fitslot-booking/backend/src/main/java/com/fitslot/service/BookingService.java`
  - `fitslot-booking/backend/src/main/java/com/fitslot/controller/BookingController.java`
- **Cách kiểm chứng**:
  - Khởi động lại Backend trên `init.sql` gốc -> kiểm tra Hibernate tự tạo bảng `reschedule_histories`.
  - Kiểm tra phí 3 khung giờ: trước `12:00` (VD `#8` sang `07:00` -> `19.000`, có làm tròn), `12:00–16:30` (20%, gồm biên `12:00` và `16:30`), từ `17:00` (30%).
  - Kiểm tra trùng giờ HLV (`#5` sang `12-23 10:00` -> `409`), nối tiếp đúng giờ kết thúc (`#5` sang `12-23 10:30` -> `200`), buổi `CANCELLED` không chặn (`#7` sang `12-26 18:00` -> `200`).
  - Kiểm tra quá 2 lần (`#9` -> `409`), buổi hôm nay (`#3` -> `409`), ngày/giờ sai (`400`), không tồn tại (`404`).
  - Gọi `GET /api/bookings/{id}` sau khi đổi lịch -> trả đủ `history` từ MySQL.

---

## Bước 4: Hoàn thiện mục 4.3 — Huỷ buổi, Xử lý vắng mặt và Báo cáo tháng (Backend)
- **Mục tiêu**: Triển khai `POST /api/bookings/{id}/cancel`, `POST /api/bookings/{id}/no-show` (theo quy tắc tự quyết trong `docs/spec.md`), và `GET /api/reports/monthly?month=YYYY-MM`.
- **Tệp tạo/sửa**:
  - `fitslot-booking/backend/src/main/java/com/fitslot/dto/CancelBookingRequest.java`
  - `fitslot-booking/backend/src/main/java/com/fitslot/dto/MonthlyReportCategoryItem.java`
  - `fitslot-booking/backend/src/main/java/com/fitslot/dto/MonthlyReportResponse.java`
  - `fitslot-booking/backend/src/main/java/com/fitslot/controller/ReportController.java`
  - `fitslot-booking/backend/src/main/java/com/fitslot/repository/BookingRepository.java`
  - `fitslot-booking/backend/src/main/java/com/fitslot/service/BookingService.java`
  - `fitslot-booking/backend/src/main/java/com/fitslot/controller/BookingController.java`
- **Cách kiểm chứng**:
  - `MEMBER` huỷ báo trước 1–2 ngày (`#4` -> phạt `66.000`, hoàn `154.000`), đúng ngày (`#1` -> phạt `93.000`, hoàn `92.000`), >= 3 ngày (`#8` -> phạt `0`, hoàn `185.000`).
  - `GYM` huỷ buổi đã đổi lịch (`#9` -> phạt `0`, hoàn `195.000`); `MEMBER` huỷ buổi đã đổi lịch -> không hoàn phí đổi lịch.
  - Bên huỷ sai -> `400`; sai trạng thái -> `409`; không tồn tại -> `404`; sau `CANCELLED` không check-in/đổi lịch được (`409`).
  - Học viên vắng mặt: `POST /api/bookings/14/no-show` -> `CANCELLED`, `cancelFee = 250000`, `refundAmount = 0`; gọi trên buổi chưa qua ngày -> `409`.
  - Báo cáo tháng `2026-11` và `2026-12` khớp số liệu tính tay; tham số sai (`month=2026-13`, thiếu `month`) -> `400`.
  - Viết và chạy bộ unit test JUnit 5 (`.\gradlew.bat test`) bao phủ các quy tắc và trường hợp biên.

---

## Bước 5: Hoàn thiện giao diện React cho 4.1, 4.2, 4.3 (Frontend)
- **Mục tiêu**: Cập nhật `bookingsApi.js`, `App.jsx`, `styles.css` hỗ trợ đầy đủ: lọc loại lớp + trạng thái, nút Check-in, đổi lịch + xem lịch sử đổi lịch (từ MySQL), huỷ buổi (chọn `MEMBER`/`GYM`), đánh dấu vắng mặt cho buổi quá hạn, và bảng báo cáo doanh thu theo tháng.
- **Tệp sửa**:
  - `fitslot-booking/frontend/src/api/bookingsApi.js`
  - `fitslot-booking/frontend/src/App.jsx`
  - `fitslot-booking/frontend/src/styles.css`
- **Cách kiểm chứng**:
  - Chạy `npm run build` tại `fitslot-booking/frontend/` không có lỗi.
  - Chạy thật Backend + Frontend, thao tác trọn vòng 4.1–4.3 trên giao diện, tải lại trang kiểm tra dữ liệu & lịch sử vẫn còn, Console không có lỗi đỏ.

---

## Bước 6: Phản biện `sample-agent.diff`, chạy kiểm chứng thật và hoàn tất `submission.md`
- **Mục tiêu**: Nạp lại `init.sql` sạch, chạy đầy đủ các kịch bản thật cho 4.1, 4.2, 4.3 và ghi nguyên văn đầu vào + kết quả thực tế vào `submission.md`; điền bảng 3 lỗi trong `sample-agent.diff` vào mục 5 của `submission.md`.
- **Tệp cập nhật**: `submission.md`.
- **Cách kiểm chứng**: Đối chiếu từng bằng chứng trong `submission.md` với mã nguồn thực chạy trên `init.sql` gốc; xác nhận `sample-agent.diff` và `init.sql` không bị chỉnh sửa.
