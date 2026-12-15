#pragma once
#include "lexora/linguistic.h"
#include <cstddef>
#include <memory>
#include <map>
#include <optional>
#include <string>
#include <string_view>
#include <vector>
namespace lexora::linguistic {
enum class Language { Spanish, BrazilianPortuguese };
enum class Pos { Pronoun, Determiner, Noun, VerbTransitive, VerbIntransitive, Adjective, Negation, VerbCopular, VerbPrepositional, Adverb, Clitic, Preposition, Conjunction, Auxiliary, Interrogative, VerbComplement, ProperPlace, ProperPerson };
enum class Number { None, Singular, Plural };
enum class Gender { None, Masculine, Feminine };
enum class Tense { None, Present, Past, Future, Imperfect, Infinitive, Gerund, Conditional, SubjunctivePresent, Participle, PassiveParticiple, SubjunctiveFuture, Imperative };
enum class Person { None, First, Second, Third };
struct Features {
    Person person=Person::None; Number number=Number::None;
    Gender gender=Gender::None; Tense tense=Tense::None;
};
struct Token { std::string surface, key; std::size_t begin=0,end=0; };
struct Form { Language language; std::string sense; Pos pos; Features features; std::string surface; std::vector<std::string> keys; };
struct NounPhrase { std::string noun, determiner, adjective; Features source_features; std::shared_ptr<const NounPhrase> possessor, coordinate; std::string cardinal; bool proper_place=false, proper_person=false; std::string pronoun_possessor{}, genitive_relation{}, prenominal_modifier{}, quantity_bound{}, lexical_prenominal{}, para_temporal{}, stacked_dem{}, adjective2{}, para_infinitive{}; std::shared_ptr<const NounPhrase> para_nominal; };
// An event modifier has an independent semantic role and an overt
// source span. It is never used as a substitute for a missing argument.
struct EventAdjunct {
    std::string kind, sense;
    std::optional<NounPhrase> nominal;
};
struct RelativeClause;
struct AdjectivePredicate { std::string sense, degree; Features features; };
struct Clause {
    std::string subject, predicate;
    Features subject_features, verb_features;
    bool negative=false; bool question=false;
    bool has_object=false; NounPhrase object;
    bool nominal_subject=false; NounPhrase subject_np;
    std::string temporal, clitic, complement_adjective;
    std::optional<NounPhrase> temporal_interval, recipient, passive_agent, clitic_antecedent;
    Features complement_features;
    bool implicit_subject=false;
    bool has_location=false, fronted_location=false; NounPhrase location;
    bool experiencer_construction=false;
    std::string modality, interrogative;
    bool has_nominal_complement=false, personal_object=false, fronted_temporal=false;
    NounPhrase nominal_complement;
    std::string path_role; NounPhrase path_place;
    bool reflexive_object=false, infinitival_clitic=false, aspectual_clitic=false, elliptical_verb=false;
    bool existential=false;
    bool shared_subject=false, postposed_subject=false;
    std::shared_ptr<const RelativeClause> relative_clause, object_relative_clause, purpose_clause;
    std::shared_ptr<const RelativeClause> activity_complement;
    std::shared_ptr<const RelativeClause> coordinated_infinitive;
    std::shared_ptr<const RelativeClause> subject_infinitive;
    std::shared_ptr<const RelativeClause> finite_subject_clause;
    std::shared_ptr<const RelativeClause> conditional_clause;
    bool suppress_subject_pronoun=false;
    std::optional<NounPhrase> adjective_complement;
    std::optional<NounPhrase> object_de_noun;
    std::shared_ptr<const RelativeClause> object_infinitive;
    std::optional<NounPhrase> comitative;
    std::optional<NounPhrase> object_like;
    std::optional<NounPhrase> predicate_pp;
    std::string predicate_pp_favor, predicate_pp_prep;
    bool please=false, please_fronted=false, alternate_de=false, temporal_before_path=false;
    std::string trailing_place;
    std::string accidental_me;
    std::optional<NounPhrase> temporal_pp;
    bool exclamative_fragment=false;
    std::string fragment_adjective;
    std::string fragment_adverb, fragment_degree;
    std::string free_relative_head;
    bool controlled_infinitive=false;
    bool passive=false;
    bool imperative=false;
    bool future_temporal_subordinate=false;
    std::string adjective_degree;
    std::string temporal_degree;
    std::string postverbal_manner;
    std::string manner_adjective, manner_degree;
    // Temporal relation over an overt nominal landmark. The existing
    // temporal_interval remains the ordinary duration construction.
    std::string temporal_relation;
    bool fronted_interval=false;
    std::string spatial_relation;
    std::optional<NounPhrase> second_landmark;
    std::vector<EventAdjunct> event_adjuncts;
    std::string adjective_coordination;
    std::vector<AdjectivePredicate> additional_adjectives;
};
struct RelativeClause {
    Clause clause;
    Pos predicate_pos;
    bool nonrestrictive;
    bool object_gap;
};
struct Result {
    lexora_linguistic_status status=LEXORA_LINGUISTIC_ABSTAIN;
    std::string text, reason, resource_id;
    std::vector<Token> tokens;
    std::vector<std::string> stages;
    std::vector<std::string> alternatives;
    std::vector<std::size_t> unknown_tokens;
    std::size_t parse_count=0;
    std::map<std::string,std::size_t> rejected_branches;
    std::size_t lexical_tokens=0, recognized_tokens=0, ambiguous_tokens=0;
    std::size_t morphology_tokens=0, resolved_ambiguous_tokens=0;
    std::string representation_json="null";
    std::string json() const;
};
class Engine {
public:
    explicit Engine(const std::string& directory);
    ~Engine();
    Engine(Engine&&) noexcept;
    Engine& operator=(Engine&&) noexcept;
    Engine(const Engine&)=delete; Engine& operator=(const Engine&)=delete;
    Result translate(std::string_view source, std::string_view target, std::string_view input) const;
private:
    struct Impl;
    std::unique_ptr<const Impl> impl_;
};
}
