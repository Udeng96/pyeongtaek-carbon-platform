package com.pyeongtaek.carbon.tree;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import java.time.*;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TreeRefreshSchedulerTest {
    @Test void schedulerEnabledForWritesButNeverForReadOnlyPreview() {
        var context=new org.springframework.boot.test.context.runner.ApplicationContextRunner()
                .withUserConfiguration(TreeRefreshScheduler.class)
                .withBean(TreeSourceClient.class,()->mock(TreeSourceClient.class))
                .withBean(TreeRefreshStore.class,()->mock(TreeRefreshStore.class))
                .withPropertyValues("app.tree-refresh.write-enabled=true","app.tree-refresh.schedule-enabled=true");
        context.run(c->assertEquals(1,c.getBeansOfType(TreeRefreshScheduler.class).size()));
        context.withPropertyValues("app.preview.read-only=true").run(c->assertTrue(c.getBeansOfType(TreeRefreshScheduler.class).isEmpty()));
        context.withPropertyValues("app.tree-refresh.write-enabled=false").run(c->assertTrue(c.getBeansOfType(TreeRefreshScheduler.class).isEmpty()));
    }
    @Test void dailyThreeAmUsesKoreaTime() throws Exception {
        var annotation=TreeRefreshScheduler.class.getMethod("refresh").getAnnotation(Scheduled.class);
        assertEquals("Asia/Seoul",annotation.zone());
        assertEquals("${app.tree-refresh.cron:0 0 3 * * *}",annotation.cron());
        var now=ZonedDateTime.of(2026,12,31,23,59,0,0,ZoneId.of(annotation.zone()));
        assertEquals(ZonedDateTime.of(2027,1,1,3,0,0,0,now.getZone()),CronExpression.parse("0 0 3 * * *").next(now));
    }
    @Test void retainsSourceYearAndRunsSameValidatedStore() {
        var source=mock(TreeSourceClient.class); var store=mock(TreeRefreshStore.class);
        var snapshot=new TreeSourceClient.Snapshot(2025,37,252,"digest",BigDecimal.ZERO,List.of());
        when(source.fetch()).thenReturn(snapshot);
        when(store.apply(snapshot)).thenReturn(new TreeRefreshStore.Result(2025,252,37,"digest",false));
        new TreeRefreshScheduler(source,store).refresh();
        var order=inOrder(store,source); order.verify(store).checkDestination(); order.verify(source).fetch(); order.verify(store).apply(snapshot);
    }
    @Test void sourceFailureDoesNotStartWrites() {
        var source=mock(TreeSourceClient.class); var store=mock(TreeRefreshStore.class);
        when(source.fetch()).thenThrow(new IllegalStateException("Incomplete batch"));
        assertDoesNotThrow(()->new TreeRefreshScheduler(source,store).refresh());
        verify(store,never()).apply(any());
    }
}
