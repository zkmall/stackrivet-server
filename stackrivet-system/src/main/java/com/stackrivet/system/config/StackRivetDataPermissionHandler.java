package com.stackrivet.system.config;

import com.baomidou.mybatisplus.extension.plugins.handler.MultiDataPermissionHandler;
import com.stackrivet.common.datascope.DataScopeColumns;
import com.stackrivet.common.datascope.DataScopeContext;
import com.stackrivet.common.datascope.DataScopePredicate;
import com.stackrivet.common.datascope.DataScopePrincipal;
import com.stackrivet.common.datascope.DeptScopeResolver;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Table;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * MyBatis-Plus data-permission handler — the row-scope analogue of
 * {@link MybatisPlusConfig.StackRivetTenantLineHandler}. For every {@code select} /
 * {@code update} / {@code delete} touching a <b>controlled</b> table it injects the
 * predicate the caller's {@link com.stackrivet.common.datascope.DataScope} resolves to.
 *
 * <p>Pipeline (all the decision logic lives in the {@code common} leaf; this class is
 * only the jsqlparser translation seam, ADR-0005 / ADR-0001):
 * <ol>
 *   <li>read the request's {@link DataScopePrincipal} from {@link DataScopeContext}
 *       (null on non-user threads → inject nothing);</li>
 *   <li>look up the table's {@code (deptColumn, ownerColumn)} from the aggregated
 *       {@link com.stackrivet.common.datascope.DataScopeTableContributor} map
 *       (absent → table not opted in → inject nothing);</li>
 *   <li>ask the framework-free {@code scope.buildPredicate(...)} for a pure
 *       {@link DataScopePredicate};</li>
 *   <li>translate it to a jsqlparser {@link Expression}, alias-qualified and
 *       id-whitelisted.</li>
 * </ol>
 *
 * <p>Fail-closed: a value failing the id whitelist, or a predicate that fails to parse,
 * collapses to {@code 1 = 0} (deny) rather than being dropped (which would be fail-open).
 * Registered after the tenant interceptor and before pagination so its predicate lands
 * in the inner query the paginator wraps.
 */
public class StackRivetDataPermissionHandler implements MultiDataPermissionHandler {

    private static final Logger log = LoggerFactory.getLogger(StackRivetDataPermissionHandler.class);

    /**
     * Snowflake ids are {@code [A-Za-z0-9_-]}. Any value failing this whitelist collapses
     * the whole predicate to {@code DenyAll} — it is never string-interpolated into SQL.
     * Defence-in-depth: the values already arrive from signed JWT claims / our own DB,
     * but this guarantees no value can break out of the literal even if that changes.
     */
    private static final Pattern SAFE_ID = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");

    private static final String DENY_ALL_SQL = "1 = 0";

    private final Map<String, DataScopeColumns> controlledTables;
    private final DeptScopeResolver deptScopeResolver;

    public StackRivetDataPermissionHandler(Map<String, DataScopeColumns> controlledTables,
                                           DeptScopeResolver deptScopeResolver) {
        this.controlledTables = Map.copyOf(controlledTables);
        this.deptScopeResolver = deptScopeResolver;
    }

    @Override
    public Expression getSqlSegment(Table table, Expression where, String mappedStatementId) {
        DataScopePrincipal principal = DataScopeContext.get();
        if (principal == null) {
            return null; // non-user thread (login JDBC, Flyway seeds, jobs) → no data-scope filter
        }
        DataScopeColumns cols = controlledTables.get(table.getName());
        if (cols == null) {
            return null; // table not opted in via a DataScopeTableContributor → no predicate
        }
        DataScopePredicate predicate = principal.scope().buildPredicate(principal, cols, deptScopeResolver);
        return toExpression(table, predicate, mappedStatementId);
    }

    private Expression toExpression(Table table, DataScopePredicate predicate, String msId) {
        String fragment = switch (predicate) {
            case DataScopePredicate.NoFilter ignored -> null;
            case DataScopePredicate.DenyAll ignored -> DENY_ALL_SQL;
            case DataScopePredicate.InValues in -> renderIn(columnPrefix(table), in);
        };
        if (fragment == null) {
            return null; // NoFilter → let the query run unfiltered (scope = all)
        }
        try {
            return CCJSqlParserUtil.parseCondExpression(fragment);
        } catch (JSQLParserException e) {
            // Our generated fragments are trivial, so this should be unreachable; if it
            // ever happens, fail CLOSED (deny) rather than dropping the predicate.
            log.error("Data-scope predicate '{}' failed to parse for {} on {} — failing closed",
                    fragment, msId, table.getName(), e);
            return denyAll();
        }
    }

    private String renderIn(String prefix, DataScopePredicate.InValues in) {
        List<String> values = in.values();
        for (String v : values) {
            if (v == null || !SAFE_ID.matcher(v).matches()) {
                log.warn("Data-scope value '{}' failed the id whitelist — failing closed (deny all)", v);
                return DENY_ALL_SQL;
            }
        }
        String col = prefix + in.column();
        if (values.size() == 1) {
            return col + " = '" + values.get(0) + "'";
        }
        String joined = values.stream().map(v -> "'" + v + "'").collect(Collectors.joining(", "));
        return col + " IN (" + joined + ")";
    }

    /** Qualify the column with the table's alias when present, else its name (handles joins). */
    private String columnPrefix(Table table) {
        if (table.getAlias() != null && table.getAlias().getName() != null
                && !table.getAlias().getName().isBlank()) {
            return table.getAlias().getName() + ".";
        }
        return table.getName() + ".";
    }

    private Expression denyAll() {
        try {
            return CCJSqlParserUtil.parseCondExpression(DENY_ALL_SQL);
        } catch (JSQLParserException unreachable) {
            throw new IllegalStateException("'1 = 0' must parse", unreachable);
        }
    }
}
