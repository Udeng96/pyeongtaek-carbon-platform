package com.pyeongtaek.carbon.tree;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TreeRefreshTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final String row = """
        [{"fbctnYr":"2025","stdgCd":"41220101  ","stdgNm":"서정동","lclsfCd":"A","lclsfNm":"자연산림",
          "sqmt1Gpp":null,"sqmt1Npp":null,"biotopWholGpp":null,"biotopWholNpp":107596.947730638,"biotopArea":79654.270172708}]
        """;
    @Test void parsesSourceYearAndTrimsKeysWithoutInventingMissingValues() throws Exception {
        var r=TreeSourceClient.parseDistrict(mapper.readTree(row),"41220101","서정동").get(0);
        assertEquals(2025,r.year()); assertEquals("41220101",r.code()); assertNull(r.gpp());
        assertEquals(new BigDecimal("107596.9477"),r.npp());
        assertEquals(new BigDecimal("79654.27017"),r.area());
    }
    @Test void rejectsEmptyDistrict() throws Exception {
        assertThrows(IllegalArgumentException.class,()->TreeSourceClient.parseDistrict(mapper.readTree("[]"),"41220101","서정동"));
    }
    @Test void rejectsWrongDistrictAndMissingRequiredField() {
        assertThrows(IllegalArgumentException.class,()->TreeSourceClient.parseDistrict(mapper.readTree(row),"41220102","서정동"));
        assertThrows(IllegalArgumentException.class,()->TreeSourceClient.parseDistrict(mapper.readTree(row.replace("107596.947730638","null")),"41220101","서정동"));
    }
    @Test void rejectsMixedYearsAndDuplicateKeys() throws Exception {
        var a=TreeSourceClient.parseDistrict(mapper.readTree(row),"41220101","서정동").get(0);
        var b=new TreeSourceClient.Row(2024,a.code(),a.name(),"B",a.categoryName(),null,null,null,a.npp(),a.area());
        assertThrows(IllegalArgumentException.class,()->TreeSourceClient.snapshot(List.of(a,a),1));
        assertThrows(IllegalArgumentException.class,()->TreeSourceClient.snapshot(List.of(a,b),1));
    }
    @Test void disabledWritesStopBeforeAnyDbAccess() {
        var jdbc=mock(JdbcTemplate.class);
        var store=new TreeRefreshStore(jdbc,mock(PlatformTransactionManager.class),false,false,false);
        assertEquals(403,assertThrows(ResponseStatusException.class,store::checkDestination).getStatusCode().value());
        verifyNoInteractions(jdbc);
    }
    @Test void productionAllowedAndUnknownDatabaseRejected() throws Exception {
        var jdbc=mock(JdbcTemplate.class); var connection=mock(Connection.class); var meta=mock(DatabaseMetaData.class);
        when(connection.getMetaData()).thenReturn(meta);
        when(meta.getURL()).thenReturn("jdbc:postgresql://192.0.2.204:5432/g6db?currentSchema=carbon");
        when(connection.getCatalog()).thenReturn("g6db");
        doAnswer(i -> ((ConnectionCallback<?>)i.getArgument(0)).doInConnection(connection)).when(jdbc).execute(any(ConnectionCallback.class));
        var store=new TreeRefreshStore(jdbc,mock(PlatformTransactionManager.class),true,false,false);
        assertDoesNotThrow(store::checkDestination);
        when(connection.isReadOnly()).thenReturn(true);
        assertEquals(403,assertThrows(ResponseStatusException.class,store::checkDestination).getStatusCode().value());
        when(connection.isReadOnly()).thenReturn(false);
        when(connection.getCatalog()).thenReturn("other_database");
        assertThrows(ResponseStatusException.class,store::checkDestination);
        when(meta.getURL()).thenReturn("jdbc:postgresql://192.0.2.78:5432/2026_pyeongtaek");
        when(connection.getCatalog()).thenReturn("2026_pyeongtaek");
        assertThrows(ResponseStatusException.class,store::checkDestination);
        assertDoesNotThrow(new TreeRefreshStore(jdbc,mock(PlatformTransactionManager.class),true,true,false)::checkDestination);
    }
    @Test void previewBlockedEvenWithBothWriteFlagsEnabled() {
        var jdbc=mock(JdbcTemplate.class);
        var store=new TreeRefreshStore(jdbc,mock(PlatformTransactionManager.class),true,true,true);
        assertThrows(ResponseStatusException.class,store::checkDestination);
        verifyNoInteractions(jdbc);
    }
    @Test void changedPreviewCannotWrite() throws Exception {
        var source=mock(TreeSourceClient.class); var store=mock(TreeRefreshStore.class);
        var data=TreeSourceClient.snapshot(TreeSourceClient.parseDistrict(mapper.readTree(row),"41220101","서정동"),1);
        when(source.fetch()).thenReturn(data);
        var controller=new TreeRefreshController(source,store);
        assertEquals(409,assertThrows(ResponseStatusException.class,()->controller.apply(
                new TreeRefreshController.ApplyRequest(2025,"0".repeat(64)))).getStatusCode().value());
        verify(store,never()).apply(any());
    }
}
