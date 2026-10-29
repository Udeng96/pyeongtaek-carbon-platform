package com.pyeongtaek.carbon.tree;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Uses the source year; repeated checks do not manufacture a new year's data. */
@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnExpression("!${app.preview.read-only:false}")
@ConditionalOnProperty(name={"app.tree-refresh.schedule-enabled","app.tree-refresh.write-enabled"},havingValue="true")
public class TreeRefreshScheduler {
    private static final Logger log=LoggerFactory.getLogger(TreeRefreshScheduler.class);
    private final TreeSourceClient source;
    private final TreeRefreshStore store;
    public TreeRefreshScheduler(TreeSourceClient source,TreeRefreshStore store) {this.source=source;this.store=store;}

    @Scheduled(cron="${app.tree-refresh.cron:0 0 3 * * *}",zone="Asia/Seoul")
    public void refresh() {
        try {
            store.checkDestination();
            var result=store.apply(source.fetch());
            log.info("Tree refresh: year={}, details={}, summaries={}, changed={}",result.year(),result.detailRows(),result.summaryRows(),result.changed());
        } catch(Exception e) {
            // All writes are transactional; a source/DB failure leaves the previous batch intact.
            log.error("Tree refresh failed; previous data retained ({})",e.getClass().getSimpleName());
        }
    }
}
