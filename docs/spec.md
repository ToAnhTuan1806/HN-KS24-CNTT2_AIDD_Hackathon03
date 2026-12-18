# FitSlot Booking — Đặc tả Yêu cầu Nghiệp vụ (Đề 03)

## 1. Tổng quan & Quy ước nền
- Hệ thống quản lý đặt lịch tập 1-1 giữa học viên và huấn luyện viên (HLV) tại phòng tập FitSlot.
- Ngày hệ thống cố định: `TODAY = 2026-12-22` (đọc từ `FITSLOT_TODAY` trong `.env`, không dùng đồng hồ máy).
- Giờ hoạt động: `06:00` đến `22:00`. Phút bắt đầu phải là `00` hoặc `30`. `endTime = startTime + trainer.sessionMinutes` (60 hoặc 90 phút) và `endTime <= 22:00`.
- Quy tắc trùng giờ HLV: hai buổi cùng `trainer_id` và cùng `session_date` trùng nhau khi `startA < endB && startB < endA`. Hai buổi nối tiếp (`endA == startB`) không trùng. Chỉ các buổi `BOOKED` và `CHECKED_IN` giữ giờ; `CANCELLED` không giữ giờ.
- Làm tròn đến nghìn đồng: phần lẻ `>= 500` làm tròn lên, `< 500` làm tròn xuống (`18.500 -> 19.000`; `18.400 -> 18.000`; `37.000 -> 37.000`).
- Định dạng lỗi thống nhất: `{ "error": "..." }` với mã HTTP `400` (dữ liệu sai), `404` (không tìm thấy), `409` (vi phạm trạng thái hoặc quy tắc nghiệp vụ).

---

## 2. Chức năng 4.1 — Sửa thứ tự danh sách, lọc theo loại lớp và Check-in

### 2.1. Sửa thứ tự danh sách & Lọc theo loại lớp
- **API**: `GET /api/bookings?status={BOOKED|CHECKED_IN|CANCELLED}&category={YOGA|BOXING|FITNESS}`
- **Thứ tự sắp xếp**: luôn tăng dần theo `sessionDate ASC`, cùng ngày theo `startTime ASC`, cùng ngày và cùng giờ theo `id ASC` (áp dụng cho cả trường hợp không lọc và có lọc).
- **Lọc**:
  - `status` (tuỳ chọn): giá trị hợp lệ `BOOKED`, `CHECKED_IN`, `CANCELLED`. Sai -> `400`.
  - `category` (tuỳ chọn): lọc theo `trainer.category`, giá trị hợp lệ `YOGA`, `BOXING`, `FITNESS`. Sai -> `400`.
  - Có thể kết hợp đồng thời `status` và `category`.
- **Phản hồi `200 OK`**: `{ "bookings": [ ... ] }`.
- **Giao diện**: thêm ô `<select>` chọn loại lớp (`Tất cả loại lớp`, `Yoga`, `Boxing`, `Thể hình`) cạnh ô chọn trạng thái.

### 2.2. Check-in buổi tập
- **API**: `POST /api/bookings/{id}/check-in`
- **Quy tắc**:
  - Không tìm thấy `id` -> `404`.
  - Trạng thái khác `BOOKED` (`CHECKED_IN` hoặc `CANCELLED`) -> `409`.
  - `sessionDate != TODAY` (buổi tương lai hoặc buổi đã qua) -> `409`.
  - Hợp lệ: đổi `status = CHECKED_IN`, lưu DB.
- **Phản hồi `200 OK`**: `{ "booking": { ... } }`.
- **Giao diện**: có nút `Check-in` cho buổi `BOOKED` đúng ngày `TODAY`.

### Trường hợp biên (4.1)
- Chuỗi rỗng `?category=` hoặc `?status=` được coi như không lọc (trả toàn bộ danh sách đúng thứ tự).
- Giá trị sai hoa/thường hoặc không tồn tại như `?category=PILATES`, `?category=yoga` -> `400`.
- Hai buổi cùng ngày và cùng giờ bắt đầu phải xếp theo `id` tăng dần.
- Check-in lại buổi vừa `CHECKED_IN` -> `409`.

---

## 3. Chức năng 4.2 — Đổi lịch buổi tập có tính phí và lưu lịch sử

### 3.1. Thiết kế bảng lịch sử MySQL (`reschedule_histories`)
Bảng tự tạo thông qua JPA Entity `RescheduleHistory` (`spring.jpa.hibernate.ddl-auto=update`):
- `id` (`BIGINT AUTO_INCREMENT PRIMARY KEY`)
- `booking_id` (`BIGINT NOT NULL`, FK -> `bookings(id)`)
- `old_date` (`DATE NOT NULL`)
- `old_start_time` (`TIME NOT NULL`)
- `new_date` (`DATE NOT NULL`)
- `new_start_time` (`TIME NOT NULL`)
- `fee` (`INT NOT NULL`)
- `rescheduled_date` (`DATE NOT NULL`, lưu `TODAY`)

### 3.2. API đổi lịch & xem lịch sử
- **Đổi lịch**: `POST /api/bookings/{id}/reschedule`
  - Request body: `{ "newDate": "YYYY-MM-DD", "newStartTime": "HH:mm" }`
  - Response `200 OK`: `{ "booking": { ... }, "fee": 19000, "history": [ ... ] }`
- **Xem chi tiết & lịch sử đổi lịch**: `GET /api/bookings/{id}`
  - Không tìm thấy `id` -> `404`.
  - Response `200 OK`: `{ "booking": { ... }, "history": [ ... ] }` (sắp xếp theo `id ASC`).

### 3.3. Quy tắc kiểm tra (theo thứ tự)
1. Không tìm thấy buổi -> `404`.
2. `status != BOOKED` (`CHECKED_IN` hoặc `CANCELLED`) -> `409`.
3. Hạn đổi: `sessionDate <= TODAY` (hôm nay hoặc đã qua) -> `409`.
4. Số lần đổi: `rescheduleCount >= 2` -> `409`.
5. `newDate`:
   - Phải đúng định dạng `YYYY-MM-DD` và là ngày lịch có thật (VD `2026-02-30` -> `400`).
   - Phải sau `TODAY` (`newDate > TODAY`). Nếu `newDate <= TODAY` -> `400`.
   - Không quá 7 ngày sau `sessionDate` hiện tại (`newDate <= sessionDate + 7 ngày`). Nếu vượt quá -> `400`.
6. `newStartTime`:
   - Đúng định dạng `HH:mm`, phút `00` hoặc `30`.
   - `newStartTime >= 06:00` và `newStartTime + trainer.sessionMinutes <= 22:00`. Sai -> `400`.
   - Trùng hệt ngày và giờ hiện tại (`newDate == sessionDate && newStartTime == startTime`) -> `400`.
7. Trùng giờ HLV: kiểm tra các buổi khác (`other.id != booking.id`) của cùng HLV trong `newDate` có trạng thái `BOOKED` hoặc `CHECKED_IN` (bỏ qua `CANCELLED`). Nếu trùng khoảng giờ -> `409`.

### 3.4. Công thức phí đổi lịch (theo `newStartTime`, trên `booking.price`)
- `newStartTime < 12:00`: `10%`
- `12:00 <= newStartTime < 17:00` (bao gồm `12:00` và `16:30`): `20%`
- `newStartTime >= 17:00` (bao gồm `17:00`): `30%`
- Làm tròn đến nghìn đồng: `fee = ((price * percent + 50_000L) / 100_000L) * 1000L`.
- Cập nhật: `sessionDate = newDate`, `startTime = newStartTime`, `rescheduleCount += 1`, `rescheduleFee += fee`, giữ nguyên HLV và `price`. Thêm bản ghi vào `reschedule_histories`.

### Trường hợp biên (4.2)
- Đổi trong cùng ngày sang giờ khác (cùng HLV): không tự báo trùng với chính buổi đó (`other.id != booking.id`).
- Đổi sang đúng biên thời gian: `06:00`, `11:30` (10%), `12:00` (20%), `16:30` (20%), `17:00` (30%), `21:00` cho HLV 60 phút, `20:30` cho HLV 90 phút (`21:00` cho HLV 90 phút -> kết thúc `22:30` -> `400`).
- Đổi sang ngày `sessionDate + 7` (biên hợp lệ) vs `sessionDate + 8` (`400`).
- Đổi buổi sang đúng khung giờ của một buổi `CANCELLED` cùng HLV: phải **cho phép** (không `409`).
- Đổi buổi nối tiếp đúng giờ kết thúc của buổi đang giữ giờ cùng HLV (VD `09:00–10:30` và `10:30–12:00`): phải **cho phép**.
- Buổi đã đổi 2 lần (VD #9) -> đổi lần 3 -> `409`.
- Tải lại trang trên giao diện: lịch sử đổi lịch vẫn tải lại từ MySQL.

---

## 4. Chức năng 4.3 — Huỷ buổi, Quy tắc vắng mặt và Báo cáo theo tháng

### 4.1. Huỷ buổi tập
- **API**: `POST /api/bookings/{id}/cancel`
- Request body: `{ "cancelledBy": "MEMBER" | "GYM" }`
- **Quy tắc**:
  1. Không tìm thấy buổi -> `404`.
  2. `status != BOOKED` -> `409`.
  3. `cancelledBy` thiếu hoặc không thuộc `{MEMBER, GYM}` -> `400`.
  4. `sessionDate < TODAY` (buổi đã qua ngày tập): không dùng thao tác huỷ thông thường -> `409` (xem mục 4.2 Quy tắc học viên vắng mặt).
- **Tính phí phạt & tiền hoàn (`daysNotice = sessionDate - TODAY >= 0`)**:
  - **Khi `cancelledBy == GYM`**:
    - `cancelFee = 0`
    - `refundAmount = price + rescheduleFee` (hoàn toàn bộ giá buổi và toàn bộ phí đổi lịch đã trả).
  - **Khi `cancelledBy == MEMBER`**:
    - `daysNotice >= 3`: phạt `0%`
    - `daysNotice == 1` hoặc `2`: phạt `30%`
    - `daysNotice == 0` (huỷ đúng ngày tập): phạt `50%`
    - `cancelFee = roundToThousand(price, percent)`
    - `refundAmount = price - cancelFee` (phí đổi lịch đã trả không được hoàn).
- Cập nhật: `status = CANCELLED`, `cancelledBy`, `cancelledDate = TODAY`, `cancelFee`, `refundAmount`.
- **Phản hồi `200 OK`**: `{ "booking": { ... } }`.
- Sau khi `CANCELLED`: check-in, đổi lịch, huỷ lại hoặc đánh dấu vắng mặt đều trả `409`.

### 4.2. Quy tắc tự quyết: Học viên vắng mặt (No-Show)
- **Câu hỏi nghiệp vụ**: Với buổi tập đã qua ngày tập (`sessionDate < TODAY`), trạng thái vẫn là `BOOKED` và học viên chưa check-in (ví dụ buổi `#14`, ngày `2026-12-19`, giá `250.000 VND`), hệ thống phải xử lý như thế nào: có tính phí phạt không, mức bao nhiêu, buổi chuyển sang trạng thái nào và thực hiện bằng thao tác nào?
- **Quyết định**:
  - **Thao tác xử lý**: bổ sung thao tác riêng **"Đánh dấu vắng mặt"** qua API `POST /api/bookings/{id}/no-show` (và nút `Vắng mặt` trên giao diện dành riêng cho các buổi `BOOKED` có `sessionDate < TODAY`). Thao tác huỷ thông thường (`POST /api/bookings/{id}/cancel`) chặn các buổi `sessionDate < TODAY` với mã `409` để tránh nhầm lẫn mức phạt với huỷ trước giờ tập.
  - **Trạng thái mới**: chuyển buổi từ `BOOKED` sang `CANCELLED`, ghi nhận `cancelledBy = MEMBER` và `cancelledDate = TODAY`.
  - **Mức phí & hoàn tiền**: phạt **100% giá buổi** (`cancelFee = price`), **không hoàn tiền** (`refundAmount = 0`), và không hoàn phí đổi lịch đã trả (nếu có).
  - **Ảnh hưởng báo cáo doanh thu**: vì buổi chuyển sang `CANCELLED` với `refundAmount = 0`, báo cáo tháng tự động ghi nhận vào `cancelledCount` và doanh thu = `price + rescheduleFee - 0` (giữ trọn 100% tiền buổi + phí đổi lịch).
- **Lý do**:
  1. HLV đã giữ lịch và chờ học viên trong suốt khung giờ tập đã trôi qua, phòng tập không thể bán lại khung giờ đó cho người khác nên không hoàn tiền (phạt 100%).
  2. Tái sử dụng đúng tập trạng thái `BOOKED / CHECKED_IN / CANCELLED` và cột sẵn có của bảng `bookings` (không phá vỡ bộ lọc trạng thái hay công thức doanh thu `CHECKED_IN` + `CANCELLED` của đề).
  3. Tách riêng thao tác `no-show` giúp lễ tân đối soát chính xác các buổi quá hạn chưa check-in mà không thể vô tình huỷ với phí thấp hơn.
- **Quy tắc kiểm tra của `POST /api/bookings/{id}/no-show`**:
  - Không tìm thấy `id` -> `404`.
  - `status != BOOKED` -> `409`.
  - `sessionDate >= TODAY` -> `409` (chưa qua ngày tập thì chưa thể đánh dấu vắng mặt).
- **Ca kiểm thử**:
  - Đầu vào: `POST /api/bookings/14/no-show` (buổi `#14`, `2026-12-19 < 2026-12-22`, `BOOKED`, `price = 250000`, `rescheduleFee = 0`).
  - Kết quả mong đợi: `200 OK`, `status = "CANCELLED"`, `cancelledBy = "MEMBER"`, `cancelledDate = "2026-12-22"`, `cancelFee = 250000`, `refundAmount = 0`. Sau đó gọi check-in/reschedule/no-show cho `#14` -> `409`. Gọi `POST /api/bookings/1/no-show` (`2026-12-22 == TODAY`) -> `409`.

### 4.3. Báo cáo theo tháng
- **API**: `GET /api/reports/monthly?month=YYYY-MM`
- **Quy tắc**:
  - `month` bắt buộc, đúng dạng `YYYY-MM` và tháng hợp lệ `01..12`. Thiếu hoặc sai -> `400`.
  - Lọc các buổi có `sessionDate` nằm trong tháng đó.
  - Luôn trả đủ 3 nhóm theo thứ tự `YOGA`, `BOXING`, `FITNESS` (không có buổi nào thì tất cả bằng `0`).
  - Mỗi nhóm gồm:
    - `category`: `YOGA` | `BOXING` | `FITNESS`
    - `checkedInCount`: số buổi `CHECKED_IN`
    - `cancelledCount`: số buổi `CANCELLED`
    - `revenue`: tổng `(price + rescheduleFee - refundAmount)` của các buổi `CHECKED_IN` và `CANCELLED` (bỏ qua `BOOKED`).
  - Kèm dòng tổng (`totalCheckedIn`, `totalCancelled`, `totalRevenue`).
- **Phản hồi `200 OK`**:
  ```json
  {
    "month": "2026-11",
    "items": [
      { "category": "YOGA", "checkedInCount": 1, "cancelledCount": 0, "revenue": 150000 },
      { "category": "BOXING", "checkedInCount": 1, "cancelledCount": 0, "revenue": 220000 },
      { "category": "FITNESS", "checkedInCount": 0, "cancelledCount": 1, "revenue": 150000 }
    ],
    "totalCheckedIn": 2,
    "totalCancelled": 1,
    "totalRevenue": 520000
  }
  ```
- **Giao diện**: khối "Báo cáo doanh thu theo tháng" có ô chọn tháng (`YYYY-MM`), hiển thị bảng 3 loại lớp + tổng.

### Trường hợp biên (4.3)
- Huỷ đúng ngày tập với giá lẻ khi chia đôi: VD `#1` (`185.000`), `50% = 92.500` -> làm tròn lên `93.000`, hoàn `92.000`.
- `MEMBER` huỷ buổi đã đổi lịch trước đó (VD `#9`, giá `150.000`, `rescheduleFee = 45.000`, báo trước 5 ngày): `cancelFee = 0`, `refundAmount = 150.000` (KHÔNG hoàn `45.000`).
- `GYM` huỷ cùng buổi `#9`: `cancelFee = 0`, `refundAmount = 195.000` (hoàn cả `45.000`).
- Báo cáo tháng không có dữ liệu (VD `2026-01`): trả về đủ 3 loại `YOGA`, `BOXING`, `FITNESS` với các số đều `0`.
- Tham số `month` sai (`month=`, `month=2026-13`, `month=2026-1`, `month=abc`, thiếu `month`) -> `400`.

---

## 5. Phạm vi không làm (Out of Scope)
- Không xây dựng đăng nhập, phân quyền tài khoản hay JWT (ứng dụng nội bộ lễ tân).
- Không quản lý CRUD huấn luyện viên (chỉ giữ nguyên `GET /api/trainers`).
- Không thanh toán trực tuyến, xuất hoá đơn PDF/Excel, gửi email/SMS nhắc lịch.
- Không sửa giá buổi hoặc đổi huấn luyện viên khi đổi lịch (giữ nguyên HLV và `price`).
- Không thay đổi cấu trúc bảng có sẵn trong `database/init.sql` và không sửa `sample-agent.diff`.
- Không cho phép đặt lịch cho ngày trong quá khứ (giữ nguyên hành vi `POST /api/bookings` hiện có).
