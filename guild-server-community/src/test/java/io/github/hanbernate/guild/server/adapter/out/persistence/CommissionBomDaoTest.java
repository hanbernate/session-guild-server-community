package io.github.hanbernate.guild.server.adapter.out.persistence;

import io.github.hanbernate.guild.server.application.orchestrator.CommissionBomDefaults;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The BOM must prune the SQL column list, not just the response: a field the
 * caller did not request must never appear in the SELECT.
 */
class CommissionBomDaoTest {

    private final JdbcCommissionQueryRepository dao =
            new JdbcCommissionQueryRepository(null, null);

    @Test
    void requestedKeysBecomeOnlyThoseColumns() {
        Bom commissions = new Bom();
        commissions.put("commissionId", BomOrValue.EMPTY);
        commissions.put("summary", BomOrValue.EMPTY);
        Bom root = new Bom();
        root.put("commissions", new BomOrValue(null, commissions));

        Bom selection = CommissionBomDao.commissionBom(root);
        String columns = dao.commissionSelectList(selection);

        assertTrue(columns.contains("q.commission_id"), columns);
        assertTrue(columns.contains("r.summary"), columns);
        assertTrue(columns.contains("q.round_no"), columns);
        assertFalse(columns.contains("r.artifacts_json"), columns);
        assertFalse(columns.contains("q.access_mode"), columns);
        assertFalse(columns.contains("q.title"), columns);
    }

    @Test
    void defaultBomUsesEveryMappedColumn() {
        String columns = dao.commissionSelectList(
                CommissionBomDao.commissionBom(CommissionBomDefaults.allFields()));

        assertTrue(columns.contains("q.status"), columns);
        assertTrue(columns.contains("q.title"), columns);
        assertTrue(columns.contains("q.group_id"), columns);
        assertTrue(columns.contains("q.access_mode"), columns);
        assertTrue(columns.contains("r.summary"), columns);
        assertTrue(columns.contains("r.outcome"), columns);
        assertTrue(columns.contains("r.artifacts_json"), columns);
        assertTrue(columns.contains("r.files_json"), columns);
    }

    @Test
    void missingItemKeysDoNotBreakTheSelect() {
        Bom commissions = new Bom();
        commissions.put("checkedAt", BomOrValue.EMPTY);
        commissions.put("code", BomOrValue.EMPTY);
        Bom root = new Bom();
        root.put("commissions", new BomOrValue(null, commissions));

        String columns = dao.commissionSelectList(CommissionBomDao.commissionBom(root));

        assertTrue(columns.contains("q.commission_id"), columns);
        assertTrue(columns.contains("q.round_no"), columns);
        assertFalse(Arrays.stream(columns.split(","))
                .anyMatch(column -> column.contains("null")), columns);
    }
}
