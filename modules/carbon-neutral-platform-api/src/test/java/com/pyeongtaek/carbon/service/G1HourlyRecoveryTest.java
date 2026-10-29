package com.pyeongtaek.carbon.service;
import org.junit.jupiter.api.Test;
import com.pyeongtaek.carbon.repository.bems.BemsStatHourlyRepository;
import com.pyeongtaek.carbon.entity.bems.BemsStatHourly;
import java.time.LocalDate;
import java.math.BigDecimal;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class G1HourlyRecoveryTest {
 @Test void replaysEveryDayAcrossOutageAndRetriesOldDates() {
  var repo=mock(BemsStatHourlyRepository.class);
  when(repo.findFirstValDate()).thenReturn("20260901");
  var service=spy(new G1BuildingSyncService(null,null,null,null,repo,null,null,null,null,null,null));
  doNothing().when(service).syncBemsStatHourly(anyString(),anyString());
  service.replayBemsHistory(LocalDate.of(2026,9,9));
  for(int day=1;day<=7;day++) verify(service).syncBemsStatHourly("2026090"+day,"electric");
  verify(service,times(42)).syncBemsStatHourly(anyString(),anyString());
  service.replayBemsHistory(LocalDate.of(2026,9,10));
  verify(service,times(2)).syncBemsStatHourly("20260901","electric");
  verify(service).syncBemsStatHourly("20260908","gas");
 }
 @Test void preservesExistingReadingsWhenSourceIsMissingAndAcceptsLateValues() {
  var old=BemsStatHourly.builder().id(12L).val0(BigDecimal.TEN).val1(BigDecimal.ZERO).build();
  var next=BemsStatHourly.builder().val1(new BigDecimal("25")).val2(BigDecimal.ZERO).build();
  G1BuildingSyncService.preserveMissingHourlyValues(next,old);
  assertEquals(12L,next.getId());assertEquals(BigDecimal.TEN,next.getVal0());
  assertEquals(new BigDecimal("25"),next.getVal1());assertEquals(BigDecimal.ZERO,next.getVal2());
  assertNull(next.getVal3());
 }
 @Test void sourceCanCorrectPreviousPositiveToExplicitZero() {
  var old=BemsStatHourly.builder().val0(BigDecimal.TEN).build();
  var next=BemsStatHourly.builder().val0(BigDecimal.ZERO).build();
  G1BuildingSyncService.preserveMissingHourlyValues(next,old);
  assertEquals(BigDecimal.ZERO,next.getVal0());
 }
}
