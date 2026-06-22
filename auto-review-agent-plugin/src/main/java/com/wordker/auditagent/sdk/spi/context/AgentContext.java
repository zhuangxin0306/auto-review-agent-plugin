package com.wordker.auditagent.sdk.spi.context;

import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import com.wordker.auditagent.sdk.model.audit.AuditResult;
import com.wordker.auditagent.sdk.model.audit.AuditArtifacts;
import com.wordker.auditagent.sdk.engine.content.PreparedAuditContent;
import com.wordker.auditagent.sdk.model.media.CaptionResult;
import com.wordker.auditagent.sdk.model.rag.RetrievalTrace;
import com.wordker.auditagent.sdk.model.risk.ModerationSignal;
import com.wordker.auditagent.sdk.spi.skill.SkillExecutor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@SuppressWarnings("deprecation")
public class AgentContext {
    private final AuditRequest request;
    private final AuditResult result = new AuditResult();
    private final List<ModerationSignal> moderationSignals = Collections.synchronizedList(new ArrayList<>());
    private final List<CaptionResult> linguisticCaptions = Collections.synchronizedList(new ArrayList<>());
    private final List<String> retrievedPolicies = Collections.synchronizedList(new ArrayList<>());
    private final List<RetrievalTrace> retrievalTraces = Collections.synchronizedList(new ArrayList<>());
    private final List<AgentVote> votes = Collections.synchronizedList(new ArrayList<>());
    private final AgentMessageBus messageBus = new AgentMessageBus();
    private final Map<String, Object> metadata = Collections.synchronizedMap(new HashMap<>());
    private PreparedAuditContent preparedContent = PreparedAuditContent.empty();
    private SkillExecutor skillExecutor = SkillExecutor.empty();

    public AgentContext(AuditRequest request) {
        this.request = request;
    }

    public AuditRequest request() {
        return request;
    }

    public AuditResult result() {
        return result;
    }

    public List<ModerationSignal> moderationSignals() {
        return moderationSignals;
    }

    public AuditArtifacts artifacts() {
        return result.getArtifacts();
    }

    /**
     * @deprecated Use {@link #artifacts()} for general-purpose content observations.
     */
    @Deprecated
    public List<CaptionResult> linguisticCaptions() {
        return linguisticCaptions;
    }

    public List<String> retrievedPolicies() {
        return retrievedPolicies;
    }

    public List<RetrievalTrace> retrievalTraces() {
        return retrievalTraces;
    }

    public Map<String, Object> metadata() {
        return metadata;
    }

    public PreparedAuditContent preparedContent() {
        return preparedContent;
    }

    public void setPreparedContent(PreparedAuditContent preparedContent) {
        this.preparedContent = preparedContent != null ? preparedContent : PreparedAuditContent.empty();
    }

    public List<AgentVote> votes() {
        return votes;
    }

    public void vote(AgentVote vote) {
        if (vote != null) {
            votes.add(vote);
            messageBus.publish(vote.getAgentName(), "agent.vote", vote);
        }
    }

    public AgentMessageBus messageBus() {
        return messageBus;
    }

    public SkillExecutor skillExecutor() {
        return skillExecutor;
    }

    public void setSkillExecutor(SkillExecutor skillExecutor) {
        this.skillExecutor = skillExecutor != null ? skillExecutor : SkillExecutor.empty();
    }
}
