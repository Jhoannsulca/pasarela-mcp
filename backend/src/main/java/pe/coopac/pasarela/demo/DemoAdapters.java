package pe.coopac.pasarela.demo;

import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import pe.coopac.pasarela.helpdesk.KnowledgePort;
import pe.coopac.pasarela.risk.CorePort;
import pe.coopac.pasarela.risk.CreditBureauPort;
import pe.coopac.pasarela.risk.Obligation;

/** Adaptadores simulados. Leen vistas con la cuenta core_reader, igual que lo haría un adaptador real. */
final class DemoAdapters {

    private DemoAdapters() {}

    @Component
    @Profile("demo")
    @DependsOn("flywayInitializer")
    static class MockCore implements CorePort, CreditBureauPort {

        private final JdbcClient core;

        MockCore(@Qualifier("core") JdbcClient core) {
            this.core = core;
        }

        @Override
        public Optional<Member> findMember(String code) {
            return core.sql("""
                    SELECT code, full_name, dni, agency, credit_type, income, spouse_income, legal_deductions, family_expenses, business_costs
                    FROM mock_core.v_member WHERE code = :code""").param("code", code).query(Member.class).optional();
        }

        @Override
        public List<Obligation> internalObligations(String memberCode) {
            return core.sql("""
                    SELECT 'COOPAC Demo' AS entity, holder, kind, credit_type, balance, installment, account
                    FROM mock_core.v_loan WHERE member_code = :code ORDER BY id""").param("code", memberCode).query(Obligation.class).list();
        }

        @Override
        public List<Obligation> externalObligations(String memberCode, String dni) {
            return core.sql("""
                    SELECT entity, holder, kind, credit_type, balance, installment, NULL::text AS account
                    FROM mock_bureau.v_debt WHERE dni = :dni ORDER BY id""").param("dni", dni).query(Obligation.class).list();
        }
    }

    @Component
    @Profile("demo")
    static class MockKnowledge implements KnowledgePort {

        private final JdbcClient db;

        MockKnowledge(JdbcClient db) {
            this.db = db;
        }

        @Override
        public List<Article> search(String query, int limit) {
            // plainto_tsquery escapa la entrada. Se cambia Y por O para tolerar preguntas completas.
            return db.sql("""
                    WITH q AS (SELECT replace(plainto_tsquery('spanish', :query)::text, ' & ', ' | ')::tsquery AS terms)
                    SELECT code, title, category, content, updated_on FROM mock_kb.article, q
                    WHERE search @@ q.terms ORDER BY ts_rank_cd(search, q.terms) DESC, code LIMIT :limit""")
                    .param("query", query).param("limit", limit).query(Article.class).list();
        }
    }
}
