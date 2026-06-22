package com.wordker.auditagent.sdk.model.media;

import com.wordker.auditagent.sdk.model.risk.QuestionResult;
import java.util.ArrayList;
import java.util.List;

/**
 * @deprecated Use com.wordker.auditagent.sdk.model.audit.AuditArtifacts.
 */
@Deprecated
@SuppressWarnings("deprecation")
public class GeneratedAssets {
    private final List<CaptionResult> captions = new ArrayList<>();
    private final List<QuestionResult> questions = new ArrayList<>();
    private final List<String> keywords = new ArrayList<>();

    public List<CaptionResult> captions() {
        return captions;
    }

    public List<QuestionResult> questions() {
        return questions;
    }

    public List<String> keywords() {
        return keywords;
    }
}
