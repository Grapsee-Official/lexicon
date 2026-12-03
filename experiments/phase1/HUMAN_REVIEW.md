# Independent review protocol

Run rule_translation.py to produce translation_results.json and human_review.csv.
The fixtures are authored engineering tests, not independently human-reviewed references.
Use at least two independent bilingual evaluators per pair/direction, blind to the implementation and each other's scores.
For each output, rate adequacy (1 completely different–5 meaning preserved), grammar (1 unintelligible–5 grammatical), naturalness (1 unnatural–5 idiomatic), tense/agreement and negation (correct/incorrect/not applicable); mark semantic errors, missing content and dialect variations. For abstentions, record whether ambiguity truly warrants abstention.
Add independently authored held-out sentences (including adjectives, questions, multiple clauses, polysemy, irregular forms, case/postpositions, idioms and negatives) BEFORE any rule tuning. Keep their source/reference and scores separate from engineering fixtures; never substitute source tokens silently. Report coverage (outputs / all cases), conditional adequacy and fluency, disagreement and adjudication separately; failed outputs and abstentions must remain visible. Do not report fixture match rate as translation accuracy.
Current limits: explicit subject, four transitive verbs, restricted singular noun phrases, three tenses, simple negation; Bengali past negative and third-person gender ambiguity abstain; no productive morphology, plural nouns, subordinate clauses, natural language disambiguation or general grammar. Curated phrase rules are reported separately from structural transfer.
No reviewer or independent quality score currently exists.
