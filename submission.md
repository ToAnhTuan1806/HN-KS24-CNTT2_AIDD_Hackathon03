# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 03
- **Họ và tên:** Tô Anh Tuấn
- **Lớp:** HN-KS24-CNTT2
- **Link repository GitHub:** https://github.com/ToAnhTuan1806/HN-KS24-CNTT2_AIDD_Hackathon03
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 21.0.10 LTS (Gradle Java 17 toolchain), Node.js v26.13.1

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp học viên vắng mặt (mục 4.3):

```text
- Quy ước dự án cho agent: AGENTS.md
- Tài liệu đặc tả (gồm trường hợp biên, phạm vi không làm và quy tắc tự quyết): docs/spec.md
- Kế hoạch chia việc theo từng bước có cách kiểm chứng: docs/plan.md
- Quyết định về trường hợp học viên vắng mặt (mục 4.3): docs/spec.md — Mục "4.2. Quy tắc tự quyết: Học viên vắng mặt (No-Show)"
  Tóm tắt: Bổ sung thao tác riêng POST /api/bookings/{id}/no-show (và nút "Vắng mặt" trên giao diện) cho buổi BOOKED đã qua ngày tập (sessionDate < TODAY). Chuyển sang CANCELLED, cancelledBy = MEMBER, cancelledDate = TODAY, phạt 100% giá buổi (cancelFee = price), hoàn 0 VND (refundAmount = 0). Thao tác huỷ thông thường POST /api/bookings/{id}/cancel trả 409 với buổi đã qua ngày tập.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Thứ tự danh sách, lọc theo loại lớp, check-in)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: thứ tự danh sách sau khi sửa, lọc loại lớp, loại sai, check-in đúng ngày, check-in khác ngày, check-in buổi không tồn tại).

```shell
# Chạy sau khi nạp lại fitslot-booking/database/init.sql và khởi động .\gradlew.bat bootRun
curl.exe -s "http://localhost:8080/api/health"
(curl.exe -s "http://localhost:8080/api/bookings" | ConvertFrom-Json).bookings | Select-Object -First 6 | ForEach-Object { "#$($_.id) $($_.sessionDate) $($_.startTime) $($_.trainer.category) $($_.status)" }
(curl.exe -s "http://localhost:8080/api/bookings?category=YOGA&status=BOOKED" | ConvertFrom-Json).bookings | ForEach-Object { "#$($_.id) $($_.sessionDate) $($_.startTime) $($_.trainer.category) $($_.status)" }
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/bookings?category=PILATES"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/1/check-in"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/1/check-in"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/2/check-in"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/999/check-in"
```

```text
=== HEALTH ===
{"ok":true,"today":"2026-12-22"}
HTTP_STATUS:200

=== 4.1.1 LIST ORDER (6 buổi đầu tiên — đúng thứ tự sessionDate ASC, startTime ASC, id ASC) ===
#18 2026-11-12 08:00 YOGA CHECKED_IN
#17 2026-11-20 18:00 FITNESS CANCELLED
#16 2026-11-28 09:00 BOXING CHECKED_IN
#22 2026-12-05 19:30 FITNESS CHECKED_IN
#20 2026-12-10 06:30 FITNESS CANCELLED
#13 2026-12-15 07:00 YOGA CHECKED_IN

=== 4.1.2 FILTER YOGA + BOOKED ===
#1 2026-12-22 07:00 YOGA BOOKED
#8 2026-12-25 19:00 YOGA BOOKED
#9 2026-12-27 08:00 YOGA BOOKED
#21 2026-12-30 12:00 YOGA BOOKED

=== 4.1.3 INVALID CATEGORY (PILATES) ===
{"error":"Invalid category filter"}
HTTP_STATUS:400

=== 4.1.4 CHECK-IN #1 (đúng ngày TODAY = 2026-12-22) ===
{"booking":{"id":1,"trainer":{"id":1,"name":"Nguyen Thu Ha","category":"YOGA","sessionPrice":185000,"sessionMinutes":60},"memberName":"Nguyen Minh Anh","sessionDate":"2026-12-22","startTime":"07:00","price":185000,"status":"CHECKED_IN","rescheduleCount":0,"rescheduleFee":0,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"08:00"}}
HTTP_STATUS:200

=== 4.1.5 CHECK-IN #1 LẦN NỮA (sai trạng thái -> 409) ===
{"error":"Only BOOKED sessions can be checked in"}
HTTP_STATUS:409

=== 4.1.6 CHECK-IN #2 (khác ngày tập 2026-12-24 != 2026-12-22 -> 409) ===
{"error":"Check-in is only allowed on the session date"}
HTTP_STATUS:409

=== 4.1.7 CHECK-IN #999 (không tồn tại -> 404) ===
{"error":"Booking not found"}
HTTP_STATUS:404
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Đổi lịch và lịch sử)

Ghi các ca: đổi sang từng khung giờ (có ca làm tròn phí), trùng giờ HLV, buổi nối tiếp đúng giờ kết thúc, đổi lần 3, ngày hoặc giờ mới sai, buổi hôm nay, xem lịch sử.

```shell
# Đổi #8 (185.000) sang <12:00 (07:00 -> 10% = 18.500 làm tròn 19.000)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/8/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-26\",\"newStartTime\":\"07:00\"}'
# Đổi #8 sang đúng mốc 12:00 (20% = 37.000)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/8/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-27\",\"newStartTime\":\"12:00\"}'
# Đổi #2 (250.000) sang mốc 16:30 (20% = 50.000)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/2/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-25\",\"newStartTime\":\"16:30\"}'
# Đổi #7 (HLV #6, 175.000) sang 2026-12-26 18:00 (trùng giờ buổi #6 đã CANCELLED -> cho phép; 30% = 52.500 làm tròn 53.000)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/7/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-26\",\"newStartTime\":\"18:00\"}'
# Đổi #5 (HLV #4, 90 phút) trùng giờ #4 (2026-12-23 09:00-10:30) tại 10:00 -> 409; nối tiếp 10:30 -> 200 (10% = 22.000)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/5/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-23\",\"newStartTime\":\"10:00\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/5/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-23\",\"newStartTime\":\"10:30\"}'
# Đổi lần 3 (#9 đã đổi 2 lần -> 409), buổi hôm nay (#3 -> 409), ngày sai/vượt 7 ngày/giờ quá 22:00 (-> 400), không tồn tại (#999 -> 404)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/9/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-28\",\"newStartTime\":\"08:00\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/3/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-25\",\"newStartTime\":\"10:00\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/10/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-02-30\",\"newStartTime\":\"09:00\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/10/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2027-01-05\",\"newStartTime\":\"09:00\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/10/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-25\",\"newStartTime\":\"21:30\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/999/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-25\",\"newStartTime\":\"09:00\"}'
# Xem lịch sử lưu trong MySQL qua API và kiểm tra trực tiếp bảng reschedule_histories
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/bookings/8"
mysql -u root -p -e "USE fitslot_db; SHOW TABLES; SELECT * FROM reschedule_histories;"
```

```text
=== 4.2.1 RESCHEDULE #8 TO 07:00 (<12:00, 10% làm tròn 18.500 -> 19.000) ===
{"fee":19000,"booking":{"id":8,"trainer":{"id":1,"name":"Nguyen Thu Ha","category":"YOGA","sessionPrice":185000,"sessionMinutes":60},"memberName":"Bui Thanh Mai","sessionDate":"2026-12-26","startTime":"07:00","price":185000,"status":"BOOKED","rescheduleCount":1,"rescheduleFee":19000,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"08:00"},"history":[{"id":1,"bookingId":8,"oldDate":"2026-12-25","oldStartTime":"19:00","newDate":"2026-12-26","newStartTime":"07:00","fee":19000,"rescheduledDate":"2026-12-22"}]}
HTTP_STATUS:200

=== 4.2.2 RESCHEDULE #8 TO 12:00 (20% = 37.000, tổng phí = 56.000) ===
{"fee":37000,"booking":{"id":8,"trainer":{"id":1,"name":"Nguyen Thu Ha","category":"YOGA","sessionPrice":185000,"sessionMinutes":60},"memberName":"Bui Thanh Mai","sessionDate":"2026-12-27","startTime":"12:00","price":185000,"status":"BOOKED","rescheduleCount":2,"rescheduleFee":56000,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"13:00"},"history":[{"id":1,"bookingId":8,"oldDate":"2026-12-25","oldStartTime":"19:00","newDate":"2026-12-26","newStartTime":"07:00","fee":19000,"rescheduledDate":"2026-12-22"},{"id":2,"bookingId":8,"oldDate":"2026-12-26","oldStartTime":"07:00","newDate":"2026-12-27","newStartTime":"12:00","fee":37000,"rescheduledDate":"2026-12-22"}]}
HTTP_STATUS:200

=== 4.2.3 RESCHEDULE #2 TO 16:30 (20% = 50.000) ===
{"fee":50000,"booking":{"id":2,"trainer":{"id":3,"name":"Pham Quoc Dung","category":"BOXING","sessionPrice":250000,"sessionMinutes":60},"memberName":"Tran Quoc Bao","sessionDate":"2026-12-25","startTime":"16:30","price":250000,"status":"BOOKED","rescheduleCount":1,"rescheduleFee":50000,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"17:30"},"history":[{"id":3,"bookingId":2,"oldDate":"2026-12-24","oldStartTime":"18:00","newDate":"2026-12-25","newStartTime":"16:30","fee":50000,"rescheduledDate":"2026-12-22"}]}
HTTP_STATUS:200

=== 4.2.4 RESCHEDULE #7 SANG KHUNG GIỜ BUỔI #6 ĐÃ HUỶ (18:00 -> 30% làm tròn 52.500 -> 53.000) ===
{"fee":53000,"booking":{"id":7,"trainer":{"id":6,"name":"Dang Mai Linh","category":"FITNESS","sessionPrice":175000,"sessionMinutes":60},"memberName":"Hoang Duc Anh","sessionDate":"2026-12-26","startTime":"18:00","price":175000,"status":"BOOKED","rescheduleCount":1,"rescheduleFee":53000,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"19:00"},"history":[{"id":4,"bookingId":7,"oldDate":"2026-12-28","oldStartTime":"07:00","newDate":"2026-12-26","newStartTime":"18:00","fee":53000,"rescheduledDate":"2026-12-22"}]}
HTTP_STATUS:200

=== 4.2.5 TRÙNG GIỜ HLV (#5 sang 12-23 10:00 đè lên #4 09:00-10:30 -> 409) ===
{"error":"The trainer already has a session at the new time"}
HTTP_STATUS:409

=== 4.2.6 NỐI TIẾP ĐÚNG GIỜ KẾT THÚC (#5 sang 12-23 10:30 -> 200, 10% = 22.000) ===
{"fee":22000,"booking":{"id":5,"trainer":{"id":4,"name":"Vo Thanh Tung","category":"BOXING","sessionPrice":220000,"sessionMinutes":90},"memberName":"Do Hai Nam","sessionDate":"2026-12-23","startTime":"10:30","price":220000,"status":"BOOKED","rescheduleCount":1,"rescheduleFee":22000,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"12:00"},"history":[{"id":5,"bookingId":5,"oldDate":"2026-12-26","oldStartTime":"17:00","newDate":"2026-12-23","newStartTime":"10:30","fee":22000,"rescheduledDate":"2026-12-22"}]}
HTTP_STATUS:200

=== 4.2.7 ĐỔI LẦN 3 (#9 -> 409) ===
{"error":"Maximum reschedule limit (2) reached"}
HTTP_STATUS:409

=== 4.2.8 BUỔI HÔM NAY (#3 -> 409) ===
{"error":"Reschedule must be requested at least 1 day before the session date"}
HTTP_STATUS:409

=== 4.2.9 NGÀY KHÔNG CÓ THẬT (2026-02-30 -> 400) ===
{"error":"newDate is not a valid calendar date"}
HTTP_STATUS:400

=== 4.2.10 VƯỢT QUÁ 7 NGÀY (2027-01-05 -> 400) ===
{"error":"newDate must be within 7 days after the current session date"}
HTTP_STATUS:400

=== 4.2.11 GIỜ KẾT THÚC QUÁ 22:00 (21:30 -> 400) ===
{"error":"The session must start at 06:00 or later and end by 22:00"}
HTTP_STATUS:400

=== 4.2.12 BUỔI KHÔNG TỒN TẠI (#999 -> 404) ===
{"error":"Booking not found"}
HTTP_STATUS:404

=== 4.2.13 XEM LỊCH SỬ #8 TỪ MYSQL ===
{"history":[{"id":1,"bookingId":8,"oldDate":"2026-12-25","oldStartTime":"19:00","newDate":"2026-12-26","newStartTime":"07:00","fee":19000,"rescheduledDate":"2026-12-22"},{"id":2,"bookingId":8,"oldDate":"2026-12-26","oldStartTime":"07:00","newDate":"2026-12-27","newStartTime":"12:00","fee":37000,"rescheduledDate":"2026-12-22"}],"booking":{"id":8,"trainer":{"id":1,"name":"Nguyen Thu Ha","category":"YOGA","sessionPrice":185000,"sessionMinutes":60},"memberName":"Bui Thanh Mai","sessionDate":"2026-12-27","startTime":"12:00","price":185000,"status":"BOOKED","rescheduleCount":2,"rescheduleFee":56000,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"13:00"}}
HTTP_STATUS:200

=== MYSQL SHOW TABLES & SELECT * FROM reschedule_histories ===
Tables_in_fitslot_db: bookings, reschedule_histories, trainers
id	booking_id	fee	new_date	new_start_time	old_date	old_start_time	rescheduled_date
1	8	19000	2026-12-26	07:00:00.000000	2026-12-25	19:00:00.000000	2026-12-22
2	8	37000	2026-12-27	12:00:00.000000	2026-12-26	07:00:00.000000	2026-12-22
3	2	50000	2026-12-25	16:30:00.000000	2026-12-24	18:00:00.000000	2026-12-22
4	7	53000	2026-12-26	18:00:00.000000	2026-12-28	07:00:00.000000	2026-12-22
5	5	22000	2026-12-23	10:30:00.000000	2026-12-26	17:00:00.000000	2026-12-22
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Huỷ buổi và báo cáo)

Ghi các ca: MEMBER huỷ báo trước 1–2 ngày, huỷ đúng ngày tập, báo trước từ 3 ngày, GYM huỷ buổi đã đổi lịch, bên huỷ sai, huỷ buổi đã check-in, học viên vắng mặt (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

```shell
# MEMBER huỷ báo trước 1 ngày (#4: 220.000 -> phạt 66.000, hoàn 154.000)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/4/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"MEMBER\"}'
# MEMBER huỷ đúng ngày tập (#3: 300.000 -> phạt 150.000, hoàn 150.000)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/3/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"MEMBER\"}'
# MEMBER huỷ báo trước >= 3 ngày buổi đã đổi lịch (#2: 250.000, phí đổi 50.000 -> phạt 0, hoàn 250.000, không hoàn phí đổi lịch)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/2/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"MEMBER\"}'
# GYM huỷ buổi đã đổi lịch (#9: 150.000, phí đổi 45.000 -> phạt 0, hoàn 195.000)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/9/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"GYM\"}'
# Ca lỗi: bên huỷ sai (400), huỷ buổi CHECKED_IN (409), không tồn tại (404), check-in & đổi lịch sau CANCELLED (409)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/19/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"ADMIN\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/1/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"MEMBER\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/999/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"MEMBER\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/4/check-in"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/4/reschedule" -H "Content-Type: application/json" -d '{\"newDate\":\"2026-12-25\",\"newStartTime\":\"09:00\"}'
# Học viên vắng mặt theo quy tắc tự quyết (#14: 2026-12-19 < TODAY): cancel thường -> 409; no-show -> 200 (phạt 250.000, hoàn 0); no-show buổi tương lai #19 -> 409
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/14/cancel" -H "Content-Type: application/json" -d '{\"cancelledBy\":\"MEMBER\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/14/no-show"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings/19/no-show"
# Báo cáo theo tháng & tham số sai
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/reports/monthly?month=2026-11"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/reports/monthly?month=2026-12"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/reports/monthly?month=2026-13"
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" "http://localhost:8080/api/reports/monthly"
# Kiểm tra không hỏng chức năng đặt buổi có sẵn (201 + chặn trùng giờ 409)
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings" -H "Content-Type: application/json" -d '{\"trainerId\":1,\"memberName\":\"Nguyen_Van_A\",\"sessionDate\":\"2026-12-29\",\"startTime\":\"09:00\"}'
curl.exe -s -w "`nHTTP_STATUS:%{http_code}" -X POST "http://localhost:8080/api/bookings" -H "Content-Type: application/json" -d '{\"trainerId\":1,\"memberName\":\"Tran_Van_B\",\"sessionDate\":\"2026-12-29\",\"startTime\":\"09:30\"}'
```

```text
=== 4.3.1 MEMBER CANCEL #4 (báo trước 1 ngày -> phạt 66.000, hoàn 154.000) ===
{"booking":{"id":4,"trainer":{"id":4,"name":"Vo Thanh Tung","category":"BOXING","sessionPrice":220000,"sessionMinutes":90},"memberName":"Pham Gia Huy","sessionDate":"2026-12-23","startTime":"09:00","price":220000,"status":"CANCELLED","rescheduleCount":0,"rescheduleFee":0,"cancelFee":66000,"refundAmount":154000,"cancelledBy":"MEMBER","cancelledDate":"2026-12-22","endTime":"10:30"}}
HTTP_STATUS:200

=== 4.3.2 MEMBER CANCEL #3 (huỷ đúng ngày tập -> phạt 150.000, hoàn 150.000) ===
{"booking":{"id":3,"trainer":{"id":5,"name":"Hoang Gia Bao","category":"FITNESS","sessionPrice":300000,"sessionMinutes":60},"memberName":"Le Thu Hang","sessionDate":"2026-12-22","startTime":"18:00","price":300000,"status":"CANCELLED","rescheduleCount":0,"rescheduleFee":0,"cancelFee":150000,"refundAmount":150000,"cancelledBy":"MEMBER","cancelledDate":"2026-12-22","endTime":"19:00"}}
HTTP_STATUS:200

=== 4.3.3 MEMBER CANCEL #2 (báo trước >=3 ngày, đã đổi lịch -> phạt 0, hoàn 250.000, KHÔNG hoàn phí đổi 50.000) ===
{"booking":{"id":2,"trainer":{"id":3,"name":"Pham Quoc Dung","category":"BOXING","sessionPrice":250000,"sessionMinutes":60},"memberName":"Tran Quoc Bao","sessionDate":"2026-12-25","startTime":"16:30","price":250000,"status":"CANCELLED","rescheduleCount":1,"rescheduleFee":50000,"cancelFee":0,"refundAmount":250000,"cancelledBy":"MEMBER","cancelledDate":"2026-12-22","endTime":"17:30"}}
HTTP_STATUS:200

=== 4.3.4 GYM CANCEL #9 (đã đổi lịch -> phạt 0, hoàn 150.000 + 45.000 = 195.000) ===
{"booking":{"id":9,"trainer":{"id":2,"name":"Le Minh Chau","category":"YOGA","sessionPrice":150000,"sessionMinutes":90},"memberName":"Dang Quang Vinh","sessionDate":"2026-12-27","startTime":"08:00","price":150000,"status":"CANCELLED","rescheduleCount":2,"rescheduleFee":45000,"cancelFee":0,"refundAmount":195000,"cancelledBy":"GYM","cancelledDate":"2026-12-22","endTime":"09:30"}}
HTTP_STATUS:200

=== 4.3.5 BÊN HUỶ SAI (ADMIN -> 400) ===
{"error":"cancelledBy must be MEMBER or GYM"}
HTTP_STATUS:400

=== 4.3.6 HUỶ BUỔI ĐÃ CHECK-IN (#1 -> 409) ===
{"error":"Only BOOKED sessions can be cancelled"}
HTTP_STATUS:409

=== 4.3.7 HUỶ BUỔI KHÔNG TỒN TẠI (#999 -> 404) ===
{"error":"Booking not found"}
HTTP_STATUS:404

=== 4.3.8 & 4.3.9 CHECK-IN VÀ ĐỔI LỊCH SAU KHI CANCELLED (#4 -> 409) ===
{"error":"Only BOOKED sessions can be checked in"}
HTTP_STATUS:409
{"error":"Only BOOKED sessions can be rescheduled"}
HTTP_STATUS:409

=== 4.3.10–4.3.12 HỌC VIÊN VẮNG MẶT (#14 quá hạn -> cancel thường 409; no-show 200 phạt 250.000 hoàn 0; #19 tương lai -> 409) ===
{"error":"Session date has already passed; use no-show action for absent members"}
HTTP_STATUS:409
{"booking":{"id":14,"trainer":{"id":3,"name":"Pham Quoc Dung","category":"BOXING","sessionPrice":250000,"sessionMinutes":60},"memberName":"Cao Minh Tri","sessionDate":"2026-12-19","startTime":"19:00","price":250000,"status":"CANCELLED","rescheduleCount":0,"rescheduleFee":0,"cancelFee":250000,"refundAmount":0,"cancelledBy":"MEMBER","cancelledDate":"2026-12-22","endTime":"20:00"}}
HTTP_STATUS:200
{"error":"Only past BOOKED sessions can be marked as no-show"}
HTTP_STATUS:409

=== 4.3.13 BÁO CÁO THÁNG 2026-11 ===
{"month":"2026-11","items":[{"category":"YOGA","checkedInCount":1,"cancelledCount":0,"revenue":150000},{"category":"BOXING","checkedInCount":1,"cancelledCount":0,"revenue":220000},{"category":"FITNESS","checkedInCount":0,"cancelledCount":1,"revenue":150000}],"totalCheckedIn":2,"totalCancelled":1,"totalRevenue":520000}
HTTP_STATUS:200

=== 4.3.14 BÁO CÁO THÁNG 2026-12 (sau chuỗi thao tác 4.1–4.3 ở trên) ===
{"month":"2026-12","items":[{"category":"YOGA","checkedInCount":2,"cancelledCount":2,"revenue":415000},{"category":"BOXING","checkedInCount":0,"cancelledCount":3,"revenue":366000},{"category":"FITNESS","checkedInCount":3,"cancelledCount":3,"revenue":960000}],"totalCheckedIn":5,"totalCancelled":8,"totalRevenue":1741000}
HTTP_STATUS:200

=== 4.3.15 & 4.3.16 BÁO CÁO THÁNG SAI / THIẾU THAM SỐ (-> 400) ===
{"error":"month is not a valid calendar month"}
HTTP_STATUS:400
{"error":"month must be a valid YYYY-MM value"}
HTTP_STATUS:400

=== KIỂM TRA CHỨC NĂNG ĐẶT BUỔI CÓ SẴN (201 + TRÙNG GIỜ 409) ===
{"booking":{"id":23,"trainer":{"id":1,"name":"Nguyen Thu Ha","category":"YOGA","sessionPrice":185000,"sessionMinutes":60},"memberName":"Nguyen_Van_A","sessionDate":"2026-12-29","startTime":"09:00","price":185000,"status":"BOOKED","rescheduleCount":0,"rescheduleFee":0,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"10:00"}}
HTTP_STATUS:201
{"error":"The trainer already has a session at this time"}
HTTP_STATUS:409
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `BookingService.java` (hàm `checkInBooking`, dòng 280–283 trong diff): `Booking booking = bookingRepository.findById(bookingId).orElse(null); if (booking == null \|\| booking.getStatus() != BookingStatus.BOOKED) { throw new ApiException(HttpStatus.CONFLICT, ...); }` | Gộp trường hợp không tìm thấy buổi (`booking == null`) chung với sai trạng thái nên trả HTTP `409 Conflict` thay vì `404 Not Found` (vi phạm quy tắc mục 3 & 4.1: buổi không tồn tại → 404). **Ví dụ dữ liệu mẫu:** trong `init.sql` chỉ có ID 1–22; khi gọi `POST /api/bookings/999/check-in`, hệ thống trả `409` (`"Only BOOKED sessions can be checked in"`) thay vì `404`. | Tìm buổi trước bằng `Booking booking = findBooking(bookingId);` để ném `ApiException(HttpStatus.NOT_FOUND, "Booking not found")` (404) khi không tồn tại, rồi mới kiểm tra `if (booking.getStatus() != BookingStatus.BOOKED)` để ném `409`. |
| 2 | `BookingService.java` (hàm `rescheduleBooking`, dòng 317 trong diff) & `BookingRepository.java` (dòng 148): `bookingRepository.findByTrainerIdAndSessionDate(trainer.getId(), newDate)` | Truy vấn toàn bộ buổi của HLV trong `newDate` bao gồm cả buổi `CANCELLED`, làm buổi đã huỷ vẫn giữ giờ và chặn đổi lịch (vi phạm mục 3 & 4.2: buổi `CANCELLED` không giữ giờ HLV). **Ví dụ dữ liệu mẫu:** HLV #6 có buổi `#6` ngày `2026-12-26` lúc `18:00` trạng thái `CANCELLED`. Khi đổi buổi `#7` (HLV #6, `2026-12-28 07:00`, `BOOKED`) sang `2026-12-26 18:00`, mã bị lỗi trả `409` báo trùng giờ dù `#6` đã huỷ. | Dùng `bookingRepository.findByTrainerIdAndSessionDateAndStatusIn(trainer.getId(), newDate, ACTIVE_STATUSES)` (với `ACTIVE_STATUSES = [BOOKED, CHECKED_IN]`), lọc bỏ chính buổi đang đổi (`!other.getId().equals(booking.getId())`), và xoá phương thức `findByTrainerIdAndSessionDate` thừa. |
| 3 | `BookingService.java` (hàm `rescheduleBooking`, dòng 325 trong diff): `int fee = Math.round(booking.getPrice() * percent / 100 / 1000) * 1000;` | Tất cả toán hạng đều là `int` nên `booking.getPrice() * percent / 100 / 1000` thực hiện phép chia nguyên (cắt cụt phần lẻ) trước khi gọi `Math.round`, khiến phần lẻ từ 500 đồng trở lên bị bỏ thay vì làm tròn lên nghìn đồng (vi phạm mục 3 & 4.2). **Ví dụ dữ liệu mẫu:** đổi buổi `#8` (giá `185.000`, `2026-12-25 19:00`) sang `2026-12-26 07:00` (10%): `185000 * 10 / 100 = 18500`, chia nguyên `/ 1000` ra `18` → tính phí `18.000` thay vì `19.000` (hụt `1.000 VND`). Tương tự `#7` (giá `175.000`) đổi sang `18:00` (30% = `52.500`) bị tính sai thành `52.000` thay vì `53.000`. | Dùng phép toán số nguyên làm tròn nửa lên chính xác (tránh sai số số thực và tràn `int`): `int fee = (int) ((((long) booking.getPrice() * percent + 50_000L) / 100_000L) * 1000L);` (phần lẻ >= 500 làm tròn lên, < 500 bỏ). |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
--- npm run build (trong fitslot-booking/frontend/) ---
> fitslot-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.41 kB │ gzip:  0.28 kB
dist/assets/index-oSMsqDNT.css    2.63 kB │ gzip:  0.98 kB
dist/assets/index-sOq_9px3.js   155.55 kB │ gzip: 49.43 kB
✓ built in 288ms

--- .\gradlew.bat test (trong fitslot-booking/backend/) ---
BUILD SUCCESSFUL in 10s (BookingServiceTest + BookingControllerTest pass)

--- git log --oneline ---
57fda6b (HEAD -> main) Hoàn thiện giao diện React cho lọc loại lớp, check-in, đổi lịch, lịch sử, huỷ buổi, vắng mặt và báo cáo tháng
306591f Hoàn thiện Backend 4.1-4.3 (sửa sắp xếp, lọc loại lớp, check-in, đổi lịch lưu lịch sử, huỷ buổi, vắng mặt, báo cáo tháng) và unit test
757f62f Thêm quy ước dự án AGENTS.md, đặc tả docs/spec.md và kế hoạch docs/plan.md
da08c52 Khởi tạo dự án starter-kit

--- git diff --stat da08c52 HEAD ---
 AGENTS.md                                          |  40 ++
 docs/plan.md                                       |  77 ++++
 docs/spec.md                                       | 183 ++++++++
 .../com/fitslot/controller/BookingController.java  |  40 +-
 .../com/fitslot/controller/ReportController.java   |  23 +
 .../java/com/fitslot/dto/CancelBookingRequest.java |   8 +
 .../com/fitslot/dto/MonthlyReportCategoryItem.java |  22 +
 .../com/fitslot/dto/MonthlyReportResponse.java     |  30 ++
 .../com/fitslot/dto/RescheduleBookingRequest.java  |  12 +
 .../java/com/fitslot/model/RescheduleHistory.java  |  64 +++
 .../com/fitslot/repository/BookingRepository.java  |   4 +-
 .../repository/RescheduleHistoryRepository.java    |   9 +
 .../java/com/fitslot/service/BookingService.java   | 250 ++++++++++-
 .../fitslot/controller/BookingControllerTest.java  | 130 ++++++
 .../com/fitslot/service/BookingServiceTest.java    | 246 +++++++++++
 fitslot-booking/frontend/src/App.jsx               | 490 +++++++++++++++++++--
 fitslot-booking/frontend/src/api/bookingsApi.js    |  49 ++-
 fitslot-booking/frontend/src/styles.css            | 231 +++++++++-
 18 files changed, 1842 insertions(+), 66 deletions(-)

--- git status (sau khi commit submission.md) ---
On branch main
nothing to commit, working tree clean

Nhận xét phạm vi sửa: Toàn bộ 18 tệp thay đổi (cộng thêm submission.md ở commit cuối) đều nằm đúng phạm vi đề bài (tài liệu chuẩn bị AGENTS.md, docs/spec.md, docs/plan.md; mã Backend/Frontend cho mục 4.1–4.3 và unit/controller tests). Không sửa sample-agent.diff hay fitslot-booking/database/init.sql và không đưa .env, backend/build/, backend/.gradle/, frontend/node_modules/ lên Git.
```
