package com.pyeongtaek.carbon.tree;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;

@Service
public class TreeRefreshStore {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final boolean enabled;
    private final boolean developmentEnabled;
    private final boolean readOnlyPreview;
    private static final List<String> COLUMNS = List.of("natural_forest", "planted_forest", "mountain_wetland",
            "lake", "river_wetland", "coastal_wetland", "agricultural", "green_space", "urban");
    public TreeRefreshStore(JdbcTemplate jdbc, PlatformTransactionManager manager,
            @Value("${app.tree-refresh.write-enabled:true}") boolean enabled,
            @Value("${app.tree-refresh.dev-write-enabled:false}") boolean developmentEnabled,
            @Value("${app.preview.read-only:false}") boolean readOnlyPreview) {
        this.jdbc=jdbc; this.transaction=new TransactionTemplate(manager); this.enabled=enabled;
        this.developmentEnabled=developmentEnabled; this.readOnlyPreview=readOnlyPreview;
    }
    public record Result(int year, int detailRows, int summaryRows, String digest, boolean changed) {}

    public void checkDestination() {
        if (!enabled || readOnlyPreview) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tree writes are disabled");
        jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {
            String url = connection.getMetaData().getURL();
            boolean production = url.matches("jdbc:postgresql://192\\.0\\.2\\.204:5432/g6db(?:\\?.*)?")
                    && "g6db".equals(connection.getCatalog());
            boolean development = developmentEnabled
                    && url.matches("jdbc:postgresql://192\\.0\\.2\\.78:5432/2026_pyeongtaek(?:\\?.*)?")
                    && "2026_pyeongtaek".equals(connection.getCatalog());
            if (connection.isReadOnly() || !(production || development))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tree destination is read-only or not allowed");
            return null;
        });
    }

    public Result apply(TreeSourceClient.Snapshot snapshot) {
        checkDestination();
        return transaction.execute(status -> {
            checkDestination();
            jdbc.execute("SET LOCAL lock_timeout = '5s'");
            jdbc.execute("SET LOCAL statement_timeout = '30s'");
            jdbc.execute("LOCK TABLE carbon.stdg_tree_absorption, carbon.stdg_tree_absorption_total IN SHARE ROW EXCLUSIVE MODE");
            // A partial source batch must not silently remove previously stored categories/districts.
            Set<String> incoming = new HashSet<>();
            snapshot.rows().forEach(r -> incoming.add(r.code()+":"+r.category()));
            var existing = jdbc.queryForList("SELECT stdg_cd || ':' || lclsf_cd FROM carbon.stdg_tree_absorption WHERE fbctn_yr=?",
                    String.class, snapshot.year());
            if (!incoming.containsAll(existing)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Existing detail keys are absent from source");
            Set<String> names = new HashSet<>();
            snapshot.rows().forEach(r -> names.add(r.name()));
            if (!names.containsAll(jdbc.queryForList("SELECT stdg_nm FROM carbon.stdg_tree_absorption_total WHERE fbctn_yr=?",
                    String.class,snapshot.year()))) throw new ResponseStatusException(HttpStatus.CONFLICT, "Existing summary districts differ from source");
            if (isCurrent(snapshot)) return new Result(snapshot.year(),snapshot.detailCount(),snapshot.districtCount(),snapshot.digest(),false);
            for (var r : snapshot.rows()) jdbc.update("""
                INSERT INTO carbon.stdg_tree_absorption AS t
                    (fbctn_yr,stdg_cd,lclsf_cd,stdg_nm,lclsf_nm,sqmt1_gpp,sqmt1_npp,biotop_whol_gpp,biotop_whol_npp,biotop_area)
                VALUES (?,?,?,?,?,?,?,?,?,?)
                ON CONFLICT (fbctn_yr,stdg_cd,lclsf_cd) DO UPDATE SET
                    stdg_nm=excluded.stdg_nm,lclsf_nm=excluded.lclsf_nm,
                    sqmt1_gpp=COALESCE(excluded.sqmt1_gpp,t.sqmt1_gpp),
                    sqmt1_npp=COALESCE(excluded.sqmt1_npp,t.sqmt1_npp),
                    biotop_whol_gpp=COALESCE(excluded.biotop_whol_gpp,t.biotop_whol_gpp),
                    biotop_whol_npp=excluded.biotop_whol_npp,biotop_area=excluded.biotop_area
                """,r.year(),r.code(),r.category(),r.name(),r.categoryName(),r.gppPerArea(),r.nppPerArea(),r.gpp(),r.npp(),r.area());
            List<String> expressions = new ArrayList<>(), updates = new ArrayList<>();
            for (int i=0; i<COLUMNS.size(); i++) {
                String c=COLUMNS.get(i);
                expressions.add("SUM(biotop_whol_npp) FILTER (WHERE lclsf_cd='"+(char)('A'+i)+"')");
                updates.add(c+"=excluded."+c);
            }
            int summaries = jdbc.update("INSERT INTO carbon.stdg_tree_absorption_total (fbctn_yr,stdg_nm,"
                +String.join(",",COLUMNS)+") SELECT fbctn_yr,stdg_nm,"+String.join(",",expressions)
                +" FROM carbon.stdg_tree_absorption WHERE fbctn_yr=? GROUP BY fbctn_yr,stdg_nm"
                +" ON CONFLICT (fbctn_yr,stdg_nm) DO UPDATE SET "+String.join(",",updates),snapshot.year());
            return new Result(snapshot.year(),snapshot.detailCount(),summaries,snapshot.digest(),true);
        });
    }
    private boolean isCurrent(TreeSourceClient.Snapshot snapshot) {
        var detail=jdbc.queryForList("SELECT * FROM carbon.stdg_tree_absorption WHERE fbctn_yr=?",snapshot.year());
        var summary=jdbc.queryForList("SELECT * FROM carbon.stdg_tree_absorption_total WHERE fbctn_yr=?",snapshot.year());
        if(detail.size()!=snapshot.detailCount() || summary.size()!=snapshot.districtCount()) return false;
        Map<String,Map<String,Object>> byKey=new HashMap<>();
        detail.forEach(r->byKey.put(r.get("stdg_cd")+":"+r.get("lclsf_cd"),r));
        Map<String,Map<String,java.math.BigDecimal>> totals=new HashMap<>();
        for(var r:snapshot.rows()) {
            var old=byKey.get(r.code()+":"+r.category());
            if(old==null || !r.name().equals(old.get("stdg_nm")) || !r.categoryName().equals(old.get("lclsf_nm"))
                    || !same(r.npp(),old.get("biotop_whol_npp")) || !same(r.area(),old.get("biotop_area"))
                    || (r.gppPerArea()!=null && !same(r.gppPerArea(),old.get("sqmt1_gpp")))
                    || (r.nppPerArea()!=null && !same(r.nppPerArea(),old.get("sqmt1_npp")))
                    || (r.gpp()!=null && !same(r.gpp(),old.get("biotop_whol_gpp")))) return false;
            totals.computeIfAbsent(r.name(),name->new HashMap<>()).put(COLUMNS.get(r.category().charAt(0)-'A'),r.npp());
        }
        for(var total:summary) {
            var expected=totals.get(total.get("stdg_nm"));
            if(expected==null) return false;
            for(String column:COLUMNS) if(!same(expected.get(column),total.get(column))) return false;
        }
        return true;
    }
    private static boolean same(java.math.BigDecimal expected,Object actual) {
        return expected==null ? actual==null : actual instanceof java.math.BigDecimal n && expected.compareTo(n)==0;
    }

}
