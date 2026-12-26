package pe.coopac.pasarela.risk;

import java.util.HashMap;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import pe.coopac.pasarela.gateway.GatewayException;
import pe.coopac.pasarela.gateway.GatewayException.Code;
import pe.coopac.pasarela.gateway.ToolHandler.ToolCall;
import pe.coopac.pasarela.risk.CorePort.Member;
import pe.coopac.pasarela.risk.RiskCalculator.Assessment;
import pe.coopac.pasarela.risk.RiskParameters.Parameter;

@Service
class RiskService {

    record Result(Member member, Assessment assessment, RiskParameters parameters) {}

    private final CorePort core;
    private final CreditBureauPort bureau;
    private final JdbcClient db;

    RiskService(CorePort core, CreditBureauPort bureau, JdbcClient db) {
        this.core = core;
        this.bureau = bureau;
        this.db = db;
    }

    Result assess(ToolCall call) {
        Member member = core.findMember(call.text("socio"))
                .orElseThrow(() -> new GatewayException(Code.NO_ENCONTRADO, "SOCIO_INEXISTENTE"));
        // ABAC: la agencia se compara con el dato leído. El mensaje es igual al de un socio inexistente.
        if (!call.allAgencies() && !member.agency().equals(call.caller().agency())) {
            throw new GatewayException(Code.NO_ENCONTRADO, "OTRA_AGENCIA");
        }
        Map<String, RiskParameters> loaded = new HashMap<>();
        Assessment assessment = RiskCalculator.assess(member, core.internalObligations(member.code()),
                bureau.externalObligations(member.code(), member.dni()), type -> loaded.computeIfAbsent(type, this::parameters));
        return new Result(member, assessment, loaded.computeIfAbsent(member.creditType(), this::parameters));
    }

    private RiskParameters parameters(String creditType) {
        Map<String, Parameter> values = new HashMap<>();
        db.sql("SELECT code, value, legal_ref FROM gw.risk_parameter WHERE credit_type IN ('TODOS', :type)")
                .param("type", creditType).query(Parameter.class).list().forEach(p -> values.put(p.code(), p));
        return new RiskParameters(values);
    }
}
