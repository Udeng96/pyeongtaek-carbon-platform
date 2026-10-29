package com.pyeongtaek.carbon.config;

import com.pyeongtaek.carbon.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReadOnlyPreviewTest {
    @Test void previewDisablesSchedulingButDefaultKeepsIt() {
        var runner = new ApplicationContextRunner().withUserConfiguration(AppConfig.class, SchedulingConfig.class);
        runner.withPropertyValues("app.preview.read-only=true").run(context ->
            assertFalse(context.containsBean("org.springframework.context.annotation.internalScheduledAnnotationProcessor")));
        runner.run(context -> assertTrue(context.containsBean("org.springframework.context.annotation.internalScheduledAnnotationProcessor")));
    }

    @Test void previewSkipsEveryStartupCollector() {
        for (Class<?> type : new Class<?>[]{G1BuildingSyncService.class, PetlangSyncService.class,
                PetlangCollectionSyncService.class, G3SyncService.class, SolarHourlyRecoveryService.class}) {
            Object service = mock(type, CALLS_REAL_METHODS);
            ReflectionTestUtils.setField(service, "readOnlyPreview", true);
            // All dependencies are absent: entering collection would fail this test.
            ReflectionTestUtils.invokeMethod(service, type == SolarHourlyRecoveryService.class ? "onReady" : "init");
        }
    }

    @Test void previewBlocksWritesAndAllowsReads() throws Exception {
        var filter = new ReadOnlyPreviewConfig().previewReadOnlyFilter().getFilter();
        var chain = mock(jakarta.servlet.FilterChain.class);
        for (String method : new String[]{"POST", "PUT", "DELETE", "PATCH"}) {
            var response = new MockHttpServletResponse();
            filter.doFilter(new MockHttpServletRequest(method, "/api/g1building/sync"), response, chain);
            assertEquals(403, response.getStatus());
        }
        verifyNoInteractions(chain);
        var request = new MockHttpServletRequest("GET", "/api/carbon/home/summary");
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        verify(chain).doFilter(request, response);
        var login = new MockHttpServletRequest("POST", "/api/auth/v1/login");
        var loginResponse = new MockHttpServletResponse();
        filter.doFilter(login, loginResponse, chain);
        verify(chain).doFilter(login, loginResponse);
    }
}
