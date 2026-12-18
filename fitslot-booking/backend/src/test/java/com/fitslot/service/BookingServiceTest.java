package com.fitslot.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.fitslot.dto.MonthlyReportResponse;
import com.fitslot.exception.ApiException;
import com.fitslot.model.Booking;
import com.fitslot.model.BookingStatus;
import com.fitslot.model.CancelledBy;
import com.fitslot.model.ClassCategory;
import com.fitslot.model.RescheduleHistory;
import com.fitslot.model.Trainer;
import com.fitslot.repository.BookingRepository;
import com.fitslot.repository.RescheduleHistoryRepository;
import com.fitslot.repository.TrainerRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {
  @Mock private BookingRepository bookingRepository;
  @Mock private TrainerRepository trainerRepository;
  @Mock private RescheduleHistoryRepository rescheduleHistoryRepository;

  private BookingService service;

  @BeforeEach
  void setUp() {
    service = new BookingService(bookingRepository, trainerRepository, rescheduleHistoryRepository, "2026-12-22");
  }

  private Trainer trainer(Long id, ClassCategory category, int price, int minutes) {
    Trainer t = new Trainer();
    t.setId(id);
    t.setName("Trainer " + id);
    t.setCategory(category);
    t.setSessionPrice(price);
    t.setSessionMinutes(minutes);
    return t;
  }

  private Booking booking(Long id, Trainer trainer, String date, String start, BookingStatus status) {
    Booking b = new Booking();
    b.setId(id);
    b.setTrainer(trainer);
    b.setMemberName("Member " + id);
    b.setSessionDate(LocalDate.parse(date));
    b.setStartTime(LocalTime.parse(start));
    b.setPrice(trainer.getSessionPrice());
    b.setStatus(status);
    return b;
  }

  @Test
  void roundFeeToThousand_handlesHalfUpBoundaries() {
    assertEquals(19000, BookingService.roundFeeToThousand(185000, 10)); // 18,500 -> 19,000
    assertEquals(37000, BookingService.roundFeeToThousand(185000, 20)); // 37,000 -> 37,000
    assertEquals(56000, BookingService.roundFeeToThousand(185000, 30)); // 55,500 -> 56,000
    assertEquals(93000, BookingService.roundFeeToThousand(185000, 50)); // 92,500 -> 93,000
    assertEquals(18000, BookingService.roundFeeToThousand(184000, 10)); // 18,400 -> 18,000
    assertEquals(66000, BookingService.roundFeeToThousand(220000, 30)); // 66,000 -> 66,000
    assertEquals(0, BookingService.roundFeeToThousand(185000, 0));
  }

  @Test
  void reschedulePercent_checksAllSlotBoundaries() {
    assertEquals(10, BookingService.reschedulePercent(LocalTime.of(6, 0)));
    assertEquals(10, BookingService.reschedulePercent(LocalTime.of(11, 30)));
    assertEquals(20, BookingService.reschedulePercent(LocalTime.of(12, 0)));
    assertEquals(20, BookingService.reschedulePercent(LocalTime.of(16, 30)));
    assertEquals(30, BookingService.reschedulePercent(LocalTime.of(17, 0)));
    assertEquals(30, BookingService.reschedulePercent(LocalTime.of(21, 0)));
  }

  @Test
  void listBookings_filtersByCategoryAndStatusAndRejectsInvalidCategory() {
    Trainer yoga = trainer(1L, ClassCategory.YOGA, 185000, 60);
    Trainer boxing = trainer(3L, ClassCategory.BOXING, 250000, 60);
    Booking b1 = booking(1L, yoga, "2026-12-22", "07:00", BookingStatus.BOOKED);
    Booking b2 = booking(2L, boxing, "2026-12-24", "18:00", BookingStatus.BOOKED);
    Booking b3 = booking(3L, yoga, "2026-12-25", "09:00", BookingStatus.CHECKED_IN);
    when(bookingRepository.findAllByOrderBySessionDateAscStartTimeAscIdAsc()).thenReturn(List.of(b1, b2, b3));

    List<Booking> filtered = service.listBookings("BOOKED", "YOGA");
    assertEquals(1, filtered.size());
    assertEquals(1L, filtered.get(0).getId());

    ApiException ex = assertThrows(ApiException.class, () -> service.listBookings(null, "PILATES"));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
  }

  @Test
  void checkInBooking_enforcesNotFoundStatusAndExactToday() {
    Trainer yoga = trainer(1L, ClassCategory.YOGA, 185000, 60);
    Booking todayBooked = booking(1L, yoga, "2026-12-22", "07:00", BookingStatus.BOOKED);
    Booking futureBooked = booking(2L, yoga, "2026-12-23", "07:00", BookingStatus.BOOKED);
    Booking cancelled = booking(6L, yoga, "2026-12-22", "08:00", BookingStatus.CANCELLED);

    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());
    assertEquals(HttpStatus.NOT_FOUND,
        assertThrows(ApiException.class, () -> service.checkInBooking(999L)).getStatus());

    when(bookingRepository.findById(6L)).thenReturn(Optional.of(cancelled));
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> service.checkInBooking(6L)).getStatus());

    when(bookingRepository.findById(2L)).thenReturn(Optional.of(futureBooked));
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> service.checkInBooking(2L)).getStatus());

    when(bookingRepository.findById(1L)).thenReturn(Optional.of(todayBooked));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    Booking result = service.checkInBooking(1L);
    assertEquals(BookingStatus.CHECKED_IN, result.getStatus());
  }

  @Test
  void rescheduleBooking_calculatesRoundedFeeSavesHistoryAndAllowsAdjacentOrCancelledSlots() {
    Trainer boxing90 = trainer(4L, ClassCategory.BOXING, 220000, 90);
    Booking existing = booking(4L, boxing90, "2026-12-23", "09:00", BookingStatus.BOOKED); // 09:00-10:30
    Booking target = booking(5L, boxing90, "2026-12-26", "17:00", BookingStatus.BOOKED);

    when(bookingRepository.findById(5L)).thenReturn(Optional.of(target));
    when(bookingRepository.findByTrainerIdAndSessionDateAndStatusIn(
        eq(4L), eq(LocalDate.of(2026, 12, 23)), eq(List.of(BookingStatus.BOOKED, BookingStatus.CHECKED_IN))))
        .thenReturn(List.of(existing));

    // Overlaps 09:00-10:30 when moving to 10:00-11:30 -> 409
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> service.rescheduleBooking(5L, "2026-12-23", "10:00")).getStatus());

    // Adjacent 10:30-12:00 does NOT overlap -> 200, fee = 10% of 220,000 = 22,000
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    when(rescheduleHistoryRepository.save(any(RescheduleHistory.class))).thenAnswer(inv -> inv.getArgument(0));
    when(rescheduleHistoryRepository.findByBookingIdOrderByIdAsc(5L)).thenReturn(List.of(new RescheduleHistory()));

    Map<String, Object> res = service.rescheduleBooking(5L, "2026-12-23", "10:30");
    assertEquals(22000, res.get("fee"));
    Booking saved = (Booking) res.get("booking");
    assertEquals(LocalDate.of(2026, 12, 23), saved.getSessionDate());
    assertEquals(LocalTime.of(10, 30), saved.getStartTime());
    assertEquals(1, saved.getRescheduleCount());
    assertEquals(22000, saved.getRescheduleFee());
    verify(rescheduleHistoryRepository).save(any(RescheduleHistory.class));
  }

  @Test
  void rescheduleBooking_rejectsInvalidDatesOverLimitAndTodaySession() {
    Trainer yoga = trainer(1L, ClassCategory.YOGA, 185000, 60);
    Booking todayBooking = booking(1L, yoga, "2026-12-22", "07:00", BookingStatus.BOOKED);
    Booking maxRescheduled = booking(9L, yoga, "2026-12-27", "08:00", BookingStatus.BOOKED);
    maxRescheduled.setRescheduleCount(2);
    Booking normalFuture = booking(8L, yoga, "2026-12-25", "19:00", BookingStatus.BOOKED);

    when(bookingRepository.findById(1L)).thenReturn(Optional.of(todayBooking));
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> service.rescheduleBooking(1L, "2026-12-24", "07:00")).getStatus());

    when(bookingRepository.findById(9L)).thenReturn(Optional.of(maxRescheduled));
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> service.rescheduleBooking(9L, "2026-12-28", "08:00")).getStatus());

    when(bookingRepository.findById(8L)).thenReturn(Optional.of(normalFuture));
    // Non-existent calendar date -> 400
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.rescheduleBooking(8L, "2026-02-29", "08:00")).getStatus());
    // More than 7 days after 2026-12-25 (max 2027-01-01) -> 400
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.rescheduleBooking(8L, "2027-01-02", "08:00")).getStatus());
    // Same date and time -> 400
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.rescheduleBooking(8L, "2026-12-25", "19:00")).getStatus());
  }

  @Test
  void cancelAndNoShow_followRulesAndSelfDecidedPolicy() {
    Trainer yoga = trainer(2L, ClassCategory.YOGA, 150000, 90);
    Trainer boxing = trainer(3L, ClassCategory.BOXING, 250000, 60);
    Booking rescheduledFuture = booking(9L, yoga, "2026-12-27", "08:00", BookingStatus.BOOKED);
    rescheduledFuture.setRescheduleCount(2);
    rescheduledFuture.setRescheduleFee(45000);

    when(bookingRepository.findById(9L)).thenReturn(Optional.of(rescheduledFuture));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    Booking gymCancelled = service.cancelBooking(9L, "GYM");
    assertEquals(BookingStatus.CANCELLED, gymCancelled.getStatus());
    assertEquals(0, gymCancelled.getCancelFee());
    assertEquals(195000, gymCancelled.getRefundAmount());
    assertEquals(CancelledBy.GYM, gymCancelled.getCancelledBy());
    assertEquals(LocalDate.of(2026, 12, 22), gymCancelled.getCancelledDate());

    // Past BOOKED session -> regular cancel returns 409; markNoShow closes with 100% penalty and 0 refund
    Booking pastAbsent = booking(14L, boxing, "2026-12-19", "19:00", BookingStatus.BOOKED);
    when(bookingRepository.findById(14L)).thenReturn(Optional.of(pastAbsent));
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> service.cancelBooking(14L, "MEMBER")).getStatus());

    Booking noShow = service.markNoShow(14L);
    assertEquals(BookingStatus.CANCELLED, noShow.getStatus());
    assertEquals(CancelledBy.MEMBER, noShow.getCancelledBy());
    assertEquals(250000, noShow.getCancelFee());
    assertEquals(0, noShow.getRefundAmount());
  }

  @Test
  void monthlyReport_aggregatesAllCategoriesAndExcludesBooked() {
    Trainer yoga = trainer(2L, ClassCategory.YOGA, 150000, 90);
    Trainer fitness = trainer(6L, ClassCategory.FITNESS, 175000, 60);

    Booking checkedIn = booking(15L, fitness, "2026-12-18", "12:00", BookingStatus.CHECKED_IN);
    checkedIn.setRescheduleFee(35000);
    Booking cancelled = booking(12L, yoga, "2026-12-23", "06:00", BookingStatus.CANCELLED);
    cancelled.setCancelFee(45000);
    cancelled.setRefundAmount(105000);
    Booking bookedIgnored = booking(1L, yoga, "2026-12-22", "07:00", BookingStatus.BOOKED);

    when(bookingRepository.findBySessionDateBetween(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
        .thenReturn(List.of(checkedIn, cancelled, bookedIgnored));

    MonthlyReportResponse report = service.getMonthlyReport("2026-12");
    assertEquals(3, report.getItems().size());
    assertEquals(ClassCategory.YOGA, report.getItems().get(0).getCategory());
    assertEquals(45000L, report.getItems().get(0).getRevenue());
    assertEquals(ClassCategory.BOXING, report.getItems().get(1).getCategory());
    assertEquals(0L, report.getItems().get(1).getRevenue());
    assertEquals(ClassCategory.FITNESS, report.getItems().get(2).getCategory());
    assertEquals(210000L, report.getItems().get(2).getRevenue());
    assertEquals(255000L, report.getTotalRevenue());

    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.getMonthlyReport("2026-13")).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> service.getMonthlyReport(null)).getStatus());
  }
}
