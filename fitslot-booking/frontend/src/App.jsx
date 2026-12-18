import { useEffect, useState } from "react";
import {
  cancelBooking,
  checkInBooking,
  createBooking,
  fetchBookingDetail,
  fetchBookings,
  fetchHealth,
  fetchMonthlyReport,
  fetchTrainers,
  markBookingNoShow,
  rescheduleBooking,
} from "./api/bookingsApi";

const INITIAL_FORM = {
  trainerId: "1",
  memberName: "",
  sessionDate: "2026-12-24",
  startTime: "09:00",
};

const STATUS_LABELS = {
  BOOKED: "Đã đặt",
  CHECKED_IN: "Đã đến tập",
  CANCELLED: "Đã huỷ",
};

const CATEGORY_LABELS = {
  YOGA: "Yoga",
  BOXING: "Boxing",
  FITNESS: "Thể hình",
};

const CANCELLED_BY_LABELS = {
  MEMBER: "Học viên",
  GYM: "Phòng tập",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [trainers, setTrainers] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", category: "" });
  const [banner, setBanner] = useState(null);

  // Reschedule panel state
  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [rescheduleForm, setRescheduleForm] = useState({ newDate: "", newStartTime: "09:00" });

  // Cancel panel state
  const [cancelTarget, setCancelTarget] = useState(null);
  const [cancelBy, setCancelBy] = useState("MEMBER");

  // History viewer state
  const [historyData, setHistoryData] = useState(null);

  // Monthly report state
  const [reportMonth, setReportMonth] = useState("2026-12");
  const [report, setReport] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, bookingsData] = await Promise.all([fetchHealth(), fetchBookings(nextFilters)]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function loadReport(month = reportMonth) {
    try {
      const data = await fetchMonthlyReport(month);
      setReport(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    fetchHealth()
      .then((healthData) => {
        setToday(healthData.today);
        const defaultMonth = healthData.today.slice(0, 7);
        setReportMonth(defaultMonth);
        setForm((prev) => ({ ...prev, sessionDate: healthData.today }));
        return Promise.all([fetchBookings(filters), fetchMonthlyReport(defaultMonth)]);
      })
      .then(([bookingsData, reportData]) => {
        setBookings(bookingsData.bookings);
        setReport(reportData);
      })
      .catch((err) => setBanner({ type: "err", text: err.message }));

    fetchTrainers()
      .then((data) => {
        setTrainers(data.trainers);
        if (data.trainers.length > 0) {
          setForm((prev) => ({ ...prev, trainerId: String(data.trainers[0].id) }));
        }
      })
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, trainerId: Number(form.trainerId) });
      setBanner({ type: "ok", text: `Đã đặt buổi #${data.booking.id}` });
      setForm((prev) => ({
        ...INITIAL_FORM,
        trainerId: trainers.length > 0 ? String(trainers[0].id) : prev.trainerId,
        sessionDate: today !== "..." ? today : INITIAL_FORM.sessionDate,
      }));
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  async function handleCheckIn(booking) {
    try {
      await checkInBooking(booking.id);
      setBanner({ type: "ok", text: `Đã check-in buổi #${booking.id} (${booking.memberName})` });
      await Promise.all([refreshList(), loadReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openReschedule(booking) {
    setCancelTarget(null);
    setRescheduleTarget(booking);
    setRescheduleForm({ newDate: booking.sessionDate, newStartTime: booking.startTime });
  }

  async function handleRescheduleSubmit(event) {
    event.preventDefault();
    if (!rescheduleTarget) return;
    try {
      const data = await rescheduleBooking(rescheduleTarget.id, rescheduleForm);
      setBanner({
        type: "ok",
        text: `Đã đổi lịch buổi #${data.booking.id} sang ${data.booking.sessionDate} ${data.booking.startTime} · Phí lần này: ${money(data.fee)}`,
      });
      setRescheduleTarget(null);
      setHistoryData({ booking: data.booking, history: data.history });
      await Promise.all([refreshList(), loadReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleOpenHistory(bookingId) {
    try {
      const data = await fetchBookingDetail(bookingId);
      setHistoryData(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openCancel(booking) {
    setRescheduleTarget(null);
    setCancelTarget(booking);
    setCancelBy("MEMBER");
  }

  async function handleCancelSubmit(event) {
    event.preventDefault();
    if (!cancelTarget) return;
    try {
      const data = await cancelBooking(cancelTarget.id, cancelBy);
      const b = data.booking;
      setBanner({
        type: "ok",
        text: `Đã huỷ buổi #${b.id} (${CANCELLED_BY_LABELS[b.cancelledBy]}) · Phí phạt: ${money(b.cancelFee)} · Hoàn: ${money(b.refundAmount)}`,
      });
      setCancelTarget(null);
      await Promise.all([refreshList(), loadReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleNoShow(booking) {
    try {
      const data = await markBookingNoShow(booking.id);
      const b = data.booking;
      setBanner({
        type: "ok",
        text: `Đã ghi nhận vắng mặt buổi #${b.id} · Phạt: ${money(b.cancelFee)} · Hoàn: ${money(b.refundAmount)}`,
      });
      await Promise.all([refreshList(), loadReport()]);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function handleReportSubmit(event) {
    event.preventDefault();
    loadReport(reportMonth);
  }

  return (
    <div className="container">
      <header className="page-header">
        <h1>FitSlot</h1>
        <div className="meta">Quản lý đặt buổi tập với huấn luyện viên · Ngày hệ thống: <strong>{today}</strong></div>
      </header>

      {banner && (
        <div className={`banner ${banner.type}`} role="status">
          <span>{banner.text}</span>
          <button type="button" className="banner-close" onClick={() => setBanner(null)} aria-label="Đóng thông báo">
            ×
          </button>
        </div>
      )}

      <section className="card">
        <h3>Đặt buổi tập</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select
            aria-label="Chọn huấn luyện viên"
            value={form.trainerId}
            onChange={(e) => setForm({ ...form, trainerId: e.target.value })}
          >
            {trainers.map((trainer) => (
              <option key={trainer.id} value={trainer.id}>
                {trainer.name} - {CATEGORY_LABELS[trainer.category]} ({money(trainer.sessionPrice)}, {trainer.sessionMinutes} phút)
              </option>
            ))}
          </select>
          <input
            aria-label="Tên học viên"
            placeholder="Tên học viên"
            value={form.memberName}
            onChange={(e) => setForm({ ...form, memberName: e.target.value })}
          />
          <span />
          <label className="field-label">
            Ngày tập
            <input type="date" value={form.sessionDate} onChange={(e) => setForm({ ...form, sessionDate: e.target.value })} />
          </label>
          <label className="field-label">
            Giờ bắt đầu
            <input type="time" step="1800" value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
          </label>
          <button type="submit">Đặt buổi</button>
        </form>
      </section>

      {rescheduleTarget && (
        <section className="card action-panel">
          <div className="panel-head">
            <h3>
              Đổi lịch buổi #{rescheduleTarget.id} — {rescheduleTarget.memberName} ({rescheduleTarget.trainer?.name})
            </h3>
            <button type="button" className="secondary" onClick={() => setRescheduleTarget(null)}>
              Đóng
            </button>
          </div>
          <p className="panel-hint">
            Lịch hiện tại: <strong>{rescheduleTarget.sessionDate}</strong> lúc{" "}
            <strong>{rescheduleTarget.startTime} - {rescheduleTarget.endTime}</strong> · Giá buổi:{" "}
            <strong>{money(rescheduleTarget.price)}</strong> · Đã đổi: {rescheduleTarget.rescheduleCount}/2 lần
          </p>
          <form className="inline-form" onSubmit={handleRescheduleSubmit}>
            <label className="field-label">
              Ngày mới
              <input
                type="date"
                value={rescheduleForm.newDate}
                onChange={(e) => setRescheduleForm({ ...rescheduleForm, newDate: e.target.value })}
              />
            </label>
            <label className="field-label">
              Giờ bắt đầu mới
              <input
                type="time"
                step="1800"
                value={rescheduleForm.newStartTime}
                onChange={(e) => setRescheduleForm({ ...rescheduleForm, newStartTime: e.target.value })}
              />
            </label>
            <button type="submit">Xác nhận đổi lịch</button>
          </form>
        </section>
      )}

      {cancelTarget && (
        <section className="card action-panel">
          <div className="panel-head">
            <h3>
              Huỷ buổi #{cancelTarget.id} — {cancelTarget.memberName} ({cancelTarget.sessionDate} {cancelTarget.startTime})
            </h3>
            <button type="button" className="secondary" onClick={() => setCancelTarget(null)}>
              Đóng
            </button>
          </div>
          <p className="panel-hint">
            Giá buổi: <strong>{money(cancelTarget.price)}</strong> · Phí đổi lịch đã trả:{" "}
            <strong>{money(cancelTarget.rescheduleFee)}</strong>
          </p>
          <form className="inline-form" onSubmit={handleCancelSubmit}>
            <label className="field-label">
              Bên huỷ
              <select value={cancelBy} onChange={(e) => setCancelBy(e.target.value)}>
                <option value="MEMBER">Học viên huỷ (MEMBER)</option>
                <option value="GYM">Phòng tập huỷ (GYM)</option>
              </select>
            </label>
            <button type="submit" className="danger">Xác nhận huỷ</button>
          </form>
        </section>
      )}

      {historyData && (
        <section className="card action-panel">
          <div className="panel-head">
            <h3>
              Lịch sử đổi lịch buổi #{historyData.booking.id} — {historyData.booking.memberName}
            </h3>
            <button type="button" className="secondary" onClick={() => setHistoryData(null)}>
              Đóng
            </button>
          </div>
          <p className="panel-hint">
            Tổng số lần đổi: <strong>{historyData.booking.rescheduleCount}</strong> · Tổng phí đổi lịch:{" "}
            <strong>{money(historyData.booking.rescheduleFee)}</strong>
          </p>
          {historyData.history.length === 0 ? (
            <p className="empty-text">Chưa có bản ghi đổi lịch nào được lưu trong hệ thống cho buổi này.</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th>
                  <th>Lịch cũ</th>
                  <th>Lịch mới</th>
                  <th>Phí đổi</th>
                  <th>Ngày thực hiện</th>
                </tr>
              </thead>
              <tbody>
                {historyData.history.map((item, idx) => (
                  <tr key={item.id}>
                    <td>{idx + 1}</td>
                    <td>{item.oldDate} {item.oldStartTime}</td>
                    <td>{item.newDate} {item.newStartTime}</td>
                    <td>{money(item.fee)}</td>
                    <td>{item.rescheduledDate}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>
      )}

      <section className="card">
        <div className="section-head">
          <h3>Danh sách buổi tập ({bookings.length})</h3>
          <div className="filter-row">
            <select
              aria-label="Lọc theo trạng thái"
              value={filters.status}
              onChange={(e) => changeFilter("status", e.target.value)}
            >
              <option value="">Tất cả trạng thái</option>
              {Object.entries(STATUS_LABELS).map(([value, label]) => (
                <option key={value} value={value}>{label}</option>
              ))}
            </select>
            <select
              aria-label="Lọc theo loại lớp"
              value={filters.category}
              onChange={(e) => changeFilter("category", e.target.value)}
            >
              <option value="">Tất cả loại lớp</option>
              {Object.entries(CATEGORY_LABELS).map(([value, label]) => (
                <option key={value} value={value}>{label}</option>
              ))}
            </select>
          </div>
        </div>

        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>Huấn luyện viên</th>
                <th>Loại</th>
                <th>Học viên</th>
                <th>Ngày</th>
                <th>Giờ</th>
                <th>Giá buổi</th>
                <th>Trạng thái</th>
                <th>Phí / Hoàn</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {bookings.map((booking) => {
                const isBooked = booking.status === "BOOKED";
                const isToday = booking.sessionDate === today;
                const isFuture = today !== "..." && booking.sessionDate > today;
                const isPast = today !== "..." && booking.sessionDate < today;

                return (
                  <tr key={booking.id}>
                    <td>#{booking.id}</td>
                    <td>{booking.trainer?.name}</td>
                    <td>{CATEGORY_LABELS[booking.trainer?.category]}</td>
                    <td>{booking.memberName}</td>
                    <td>{booking.sessionDate}</td>
                    <td className="nowrap">{booking.startTime} - {booking.endTime}</td>
                    <td className="nowrap">{money(booking.price)}</td>
                    <td>
                      <span className={`badge badge-${booking.status.toLowerCase()}`}>
                        {STATUS_LABELS[booking.status] || booking.status}
                      </span>
                      {booking.status === "CANCELLED" && booking.cancelledBy && (
                        <div className="sub-meta">
                          {CANCELLED_BY_LABELS[booking.cancelledBy]} ({booking.cancelledDate})
                        </div>
                      )}
                      {isBooked && isPast && <div className="sub-meta warn-text">Quá ngày chưa check-in</div>}
                    </td>
                    <td className="fee-col">
                      {booking.rescheduleCount > 0 && (
                        <div>Đổi ({booking.rescheduleCount}x): {money(booking.rescheduleFee)}</div>
                      )}
                      {booking.status === "CANCELLED" && (
                        <div>
                          Phạt: {money(booking.cancelFee)} · Hoàn: {money(booking.refundAmount)}
                        </div>
                      )}
                      {booking.rescheduleCount === 0 && booking.status !== "CANCELLED" && "—"}
                    </td>
                    <td>
                      <div className="actions-cell">
                        {isBooked && isToday && (
                          <button type="button" className="btn-sm" onClick={() => handleCheckIn(booking)}>
                            Check-in
                          </button>
                        )}
                        {isBooked && isFuture && (
                          <button type="button" className="btn-sm secondary" onClick={() => openReschedule(booking)}>
                            Đổi lịch
                          </button>
                        )}
                        {isBooked && !isPast && (
                          <button type="button" className="btn-sm danger" onClick={() => openCancel(booking)}>
                            Huỷ
                          </button>
                        )}
                        {isBooked && isPast && (
                          <button type="button" className="btn-sm warn" onClick={() => handleNoShow(booking)}>
                            Vắng mặt
                          </button>
                        )}
                        <button type="button" className="btn-sm ghost" onClick={() => handleOpenHistory(booking.id)}>
                          Lịch sử{booking.rescheduleCount > 0 ? ` (${booking.rescheduleCount})` : ""}
                        </button>
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </section>

      <section className="card">
        <div className="section-head">
          <h3>Báo cáo doanh thu theo tháng</h3>
          <form className="filter-row" onSubmit={handleReportSubmit}>
            <input
              aria-label="Chọn tháng báo cáo"
              type="month"
              value={reportMonth}
              onChange={(e) => setReportMonth(e.target.value)}
            />
            <button type="submit">Xem báo cáo</button>
          </form>
        </div>

        {report && (
          <table>
            <thead>
              <tr>
                <th>Loại lớp</th>
                <th>Số buổi đã tập (CHECKED_IN)</th>
                <th>Số buổi bị huỷ (CANCELLED)</th>
                <th>Doanh thu</th>
              </tr>
            </thead>
            <tbody>
              {report.items.map((item) => (
                <tr key={item.category}>
                  <td>{CATEGORY_LABELS[item.category]} ({item.category})</td>
                  <td>{item.checkedInCount}</td>
                  <td>{item.cancelledCount}</td>
                  <td>{money(item.revenue)}</td>
                </tr>
              ))}
              <tr className="total-row">
                <td>Tổng cộng ({report.month})</td>
                <td>{report.totalCheckedIn}</td>
                <td>{report.totalCancelled}</td>
                <td>{money(report.totalRevenue)}</td>
              </tr>
            </tbody>
          </table>
        )}
      </section>
    </div>
  );
}
