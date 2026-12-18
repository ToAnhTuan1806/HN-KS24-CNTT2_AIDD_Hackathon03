package com.fitslot.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fitslot.dto.MonthlyReportCategoryItem;
import com.fitslot.dto.MonthlyReportResponse;
import com.fitslot.exception.ApiException;
import com.fitslot.model.Booking;
import com.fitslot.model.BookingStatus;
import com.fitslot.model.CancelledBy;
import com.fitslot.model.ClassCategory;
import com.fitslot.model.RescheduleHistory;
import com.fitslot.model.Trainer;
import com.fitslot.service.BookingService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({BookingController.class, ReportController.class})
class BookingControllerTest {
  @Autowired private MockMvc mockMvc;
  @MockBean private BookingService bookingService;

  private Booking sampleBooking(Long id, BookingStatus status) {
    Trainer t = new Trainer();
    t.setId(1L);
    t.setName("Nguyen Thu Ha");
    t.setCategory(ClassCategory.YOGA);
    t.setSessionPrice(185000);
    t.setSessionMinutes(60);

    Booking b = new Booking();
    b.setId(id);
    b.setTrainer(t);
    b.setMemberName("Nguyen Minh Anh");
    b.setSessionDate(LocalDate.of(2026, 12, 22));
    b.setStartTime(LocalTime.of(7, 0));
    b.setPrice(185000);
    b.setStatus(status);
    return b;
  }

  @Test
  void endpointsReturnExpectedJsonContractsAndErrorFormat() throws Exception {
    Booking checkedIn = sampleBooking(1L, BookingStatus.CHECKED_IN);
    when(bookingService.checkInBooking(1L)).thenReturn(checkedIn);
    mockMvc.perform(post("/api/bookings/1/check-in"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.id").value(1))
        .andExpect(jsonPath("$.booking.status").value("CHECKED_IN"));

    when(bookingService.checkInBooking(999L))
        .thenThrow(new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    mockMvc.perform(post("/api/bookings/999/check-in"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Booking not found"));

    RescheduleHistory h = new RescheduleHistory();
    h.setId(1L);
    h.setBookingId(8L);
    h.setOldDate(LocalDate.of(2026, 12, 25));
    h.setOldStartTime(LocalTime.of(19, 0));
    h.setNewDate(LocalDate.of(2026, 12, 26));
    h.setNewStartTime(LocalTime.of(7, 0));
    h.setFee(19000);
    h.setRescheduledDate(LocalDate.of(2026, 12, 22));

    Booking rescheduled = sampleBooking(8L, BookingStatus.BOOKED);
    rescheduled.setRescheduleCount(1);
    rescheduled.setRescheduleFee(19000);
    when(bookingService.rescheduleBooking(8L, "2026-12-26", "07:00"))
        .thenReturn(Map.of("booking", rescheduled, "fee", 19000, "history", List.of(h)));

    mockMvc.perform(post("/api/bookings/8/reschedule")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"newDate\":\"2026-12-26\",\"newStartTime\":\"07:00\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fee").value(19000))
        .andExpect(jsonPath("$.booking.rescheduleCount").value(1))
        .andExpect(jsonPath("$.history[0].fee").value(19000));

    Booking cancelled = sampleBooking(4L, BookingStatus.CANCELLED);
    cancelled.setCancelledBy(CancelledBy.MEMBER);
    cancelled.setCancelFee(66000);
    cancelled.setRefundAmount(154000);
    when(bookingService.cancelBooking(4L, "MEMBER")).thenReturn(cancelled);

    mockMvc.perform(post("/api/bookings/4/cancel")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"cancelledBy\":\"MEMBER\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.status").value("CANCELLED"))
        .andExpect(jsonPath("$.booking.cancelFee").value(66000))
        .andExpect(jsonPath("$.booking.refundAmount").value(154000));

    MonthlyReportResponse report = new MonthlyReportResponse(
        "2026-11",
        List.of(
            new MonthlyReportCategoryItem(ClassCategory.YOGA, 1, 0, 150000),
            new MonthlyReportCategoryItem(ClassCategory.BOXING, 1, 0, 220000),
            new MonthlyReportCategoryItem(ClassCategory.FITNESS, 0, 1, 150000)),
        2, 1, 520000);
    when(bookingService.getMonthlyReport("2026-11")).thenReturn(report);

    mockMvc.perform(get("/api/reports/monthly").param("month", "2026-11"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.month").value("2026-11"))
        .andExpect(jsonPath("$.items.length()").value(3))
        .andExpect(jsonPath("$.totalRevenue").value(520000));

    when(bookingService.getMonthlyReport(isNull()))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "month must be a valid YYYY-MM value"));
    mockMvc.perform(get("/api/reports/monthly"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").exists());
  }
}
