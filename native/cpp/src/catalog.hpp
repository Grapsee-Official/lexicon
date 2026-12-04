// Canonical external data contract: staged catalog v2 SQLite, read-only.
// Internal to the engine; no legacy .ht/.dawg sidecars or writable database.
#pragma once
#include "lexicon/engine.hpp"
#include "lexicon/unicode.hpp"
#include <sqlite3.h>
#include <algorithm>
#include <charconv>
#include <cstdint>
#include <limits>
#include <memory>
#include <numeric>
#include <string>
#include <vector>

namespace lexicon::detail {
struct Statement {
    sqlite3_stmt* p=nullptr;
    Statement(sqlite3* db,const std::string& sql) {
        if(sqlite3_prepare_v2(db,sql.c_str(),-1,&p,nullptr)!=SQLITE_OK) {
            sqlite3_finalize(p);p=nullptr;
        }
    }
    ~Statement(){sqlite3_finalize(p);}
    Statement(const Statement&)=delete;
    void reset() noexcept { if(p){sqlite3_reset(p);sqlite3_clear_bindings(p);} }
    explicit operator bool()const{return p!=nullptr;}
    bool bind(int i,std::string_view s){return p && s.size()<=static_cast<size_t>(std::numeric_limits<int>::max()) &&
      sqlite3_bind_text(p,i,s.empty()?"":s.data(),static_cast<int>(s.size()),SQLITE_TRANSIENT)==SQLITE_OK;}
    bool bind_int(int i,int n){return p && sqlite3_bind_int(p,i,n)==SQLITE_OK;}
    std::string text(int i)const {
        auto v=sqlite3_column_text(p,i);
        return v?std::string(reinterpret_cast<const char*>(v),sqlite3_column_bytes(p,i)):std::string();
    }
    bool row(){return p && sqlite3_step(p)==SQLITE_ROW;}
};
// All access is serialized by LexiconEngine::Impl::mutex. A lease clears
// bindings and releases the read cursor on every exit, including exceptions.
struct StatementLease {
    Statement& statement;
    explicit StatementLease(Statement& s):statement(s){statement.reset();}
    ~StatementLease(){statement.reset();}
    StatementLease(const StatementLease&)=delete;
};
class Catalog {
    sqlite3* db_=nullptr;
    std::unique_ptr<Statement> by_id_statement_, array_statement_;
    static constexpr const char* columns="w.id,w.word,w.phonetic,w.part_of_speech,w.definitions,w.etymology,w.synonyms,w.antonyms,w.examples,w.language";
    std::vector<std::string> array(const std::string& json) const {
        std::vector<std::string> out;
        auto& s=*array_statement_;
        StatementLease lease(s);
        if(s.bind(1,json.empty()?"[]":json)) while(s.row()) out.push_back(s.text(0));
        return out;
    }
    WordEntry entry(const Statement& s)const {
        return {s.text(0),s.text(1),s.text(2),s.text(3),array(s.text(4)),s.text(5),
                array(s.text(6)),array(s.text(7)),array(s.text(8)),s.text(9)};
    }
    static int bound(size_t n){return static_cast<int>(std::min<size_t>(n,500));}
    static std::string fold(std::string_view s){return unicode::casefold(s);}
    static bool usable(std::string_view s){return !s.empty() && s.size()<=4096 && s.find('\0')==std::string_view::npos;}
public:
    ~Catalog(){array_statement_.reset();by_id_statement_.reset();if(db_) sqlite3_close(db_);}
    Catalog()=default;
    Catalog(const Catalog&)=delete;
    static std::unique_ptr<Catalog> open(const std::string& path) {
        auto c=std::make_unique<Catalog>();
        if(sqlite3_open_v2(path.c_str(),&c->db_,SQLITE_OPEN_READONLY|SQLITE_OPEN_FULLMUTEX,nullptr)!=SQLITE_OK) return nullptr;
        sqlite3* db=c->db_;
        if(sqlite3_db_readonly(db,"main")!=1 ||
           sqlite3_exec(db,"PRAGMA query_only=ON; PRAGMA trusted_schema=OFF; PRAGMA cache_size=-4096;",nullptr,nullptr,nullptr)!=SQLITE_OK) return nullptr;
        Statement version(db,"SELECT (SELECT value FROM catalog_metadata WHERE key='catalog_version'),"
                             "(SELECT value FROM catalog_metadata WHERE key='schema_version')");
        if(!version.row() || version.text(0)!="2" || version.text(1)!="2")return nullptr;
        // Cheap manifest consistency check at the engine boundary. Full file
        // hash, integrity and row-count validation remain the staging gate.
        Statement counts(db,"SELECT (SELECT value FROM catalog_metadata WHERE key='word_count'),"
                            "(SELECT value FROM catalog_metadata WHERE key='translation_count'),"
                            "coalesce(sum(word_count),0),coalesce(sum(translation_count),0),count(*) "
                            "FROM catalog_languages");
        if(!counts.row())return nullptr;
        auto parse_count=[](const std::string& text,std::uint64_t& out){
            auto result=std::from_chars(text.data(),text.data()+text.size(),out);
            return result.ec==std::errc{}&&result.ptr==text.data()+text.size();
        };
        std::uint64_t declared=0,translated=0,word_sum=0,translation_sum=0,languages=0;
        if(!parse_count(counts.text(0),declared)||!parse_count(counts.text(1),translated)||
           !parse_count(counts.text(2),word_sum)||!parse_count(counts.text(3),translation_sum)||
           !parse_count(counts.text(4),languages)||!declared||!languages||
           declared!=word_sum||translated!=translation_sum)return nullptr;
        Statement has_words(db,"SELECT 1 FROM words LIMIT 1");
        if(!has_words.row())return nullptr;
        Statement schema(db,"SELECT "+std::string(columns)+" FROM words w JOIN word_lookup k ON k.id=w.id "
                           "JOIN catalog_word_languages l ON l.id=w.id LIMIT 0");
        Statement fts(db,"SELECT rowid FROM words_fts WHERE words_fts MATCH ? LIMIT 0");
        Statement sources(db,"SELECT source_language,page_title,page_url FROM word_sources LIMIT 0");
        Statement translations(db,"SELECT target_language,source_language,translated,transliteration,sense FROM translations LIMIT 0");
        Statement json(db,"SELECT value FROM json_each('[\"probe\"]')");
        if(!schema||!fts||!sources||!translations||!json.row()||json.text(0)!="probe")return nullptr;
        c->by_id_statement_=std::make_unique<Statement>(db,"SELECT "+std::string(columns)+" FROM words w WHERE w.id=?");
        c->array_statement_=std::make_unique<Statement>(db,"SELECT value FROM json_each(?) WHERE type='text' ORDER BY key");
        if(!*c->by_id_statement_||!*c->array_statement_)return nullptr;
        return c;
    }
    std::optional<WordEntry> by_id(const std::string& id) const {
        auto& s=*by_id_statement_;
        StatementLease lease(s);
        if(s.bind(1,id)&&s.row())return entry(s);
        return std::nullopt;
    }
    std::vector<WordEntry> exact(std::string_view input,std::string_view language,size_t limit)const {
        std::vector<WordEntry> out;
        if(!usable(input)||!limit)return out;
        auto normalized=unicode::normalize_nfc(input);
        auto key=fold(normalized);
        // Identity stays stable for homographs and across language scopes.
        Statement s(db_,"SELECT "+std::string(columns)+" FROM words w JOIN word_lookup k ON k.id=w.id "
           "JOIN catalog_word_languages l ON l.id=w.id WHERE k.folded=? AND (?='' OR l.code=?) "
           "ORDER BY (w.word_nfc<>?),l.code,w.id LIMIT ?");
        if(s.bind(1,key)&&s.bind(2,language)&&s.bind(3,language)&&s.bind(4,normalized)&&s.bind_int(5,bound(limit)))
            while(s.row())out.push_back(entry(s));
        return out;
    }
    std::vector<WordEntry> prefix(std::string_view input,size_t limit)const {
        std::vector<WordEntry> out;
        if(!limit||input.size()>4096||input.find('\0')!=std::string_view::npos)return out;
        auto key=fold(input), upper=key;
        // UTF-8 binary order: next byte-prefix bound, not a wildcard pattern.
        bool bounded=false;
        for(size_t i=upper.size();i>0;--i) {
            auto byte=static_cast<unsigned char>(upper[i-1]);
            if(byte<255){upper[i-1]=static_cast<char>(byte+1);upper.resize(i);bounded=true;break;}
        }
        Statement s(db_,"SELECT "+std::string(columns)+" FROM word_lookup k JOIN words w ON w.id=k.id "
           "WHERE k.folded>=? "+std::string(bounded?"AND k.folded<? ":"")+"ORDER BY k.folded,w.id LIMIT ?");
        if(!s.bind(1,key))return out;
        if(bounded&&!s.bind(2,upper))return out;
        if(!s.bind_int(bounded?3:2,bound(limit)))return out;
        while(s.row())out.push_back(entry(s));
        return out;
    }
    std::vector<WordEntry> full_text(std::string_view query,std::string_view language,size_t limit)const {
        std::vector<WordEntry> out;
        if(!usable(query)||!limit)return out;
        // Literal quoted FTS4 phrase, no raw operator/query injection.
        std::string phrase="\"";
        for(char c:unicode::normalize_nfc(query)){phrase+=c;if(c=='"')phrase+='"';}
        phrase+='"';
        Statement s(db_,"SELECT "+std::string(columns)+" FROM words_fts JOIN words w ON w.rowid=words_fts.rowid "
          "JOIN catalog_word_languages l ON l.id=w.id WHERE words_fts MATCH ? AND (?='' OR l.code=?) ORDER BY w.word_nfc,w.id LIMIT ?");
        if(s.bind(1,phrase)&&s.bind(2,language)&&s.bind(3,language)&&s.bind_int(4,bound(limit)))
            while(s.row())out.push_back(entry(s));
        return out;
    }
    std::vector<LexiconSearchResult> fuzzy(std::string_view input,int max_distance,size_t limit)const {
        std::vector<LexiconSearchResult> out;
        if(!usable(input)||max_distance<0||max_distance>2||!limit)return out;
        if(max_distance==0){for(auto& e:prefix(input,limit))out.push_back({std::move(e),0});return out;}
        auto q=unicode::utf8_to_utf32(fold(input));
        if(q.empty()||q.size()>128)return out;
        Statement s(db_,"SELECT folded,id FROM word_lookup WHERE length(folded) BETWEEN ? AND ? ORDER BY folded,id");
        if(!s.bind_int(1,std::max(0,static_cast<int>(q.size())-max_distance))||!s.bind_int(2,static_cast<int>(q.size())+max_distance))return out;
        struct Hit{int distance;std::string key,id;};
        auto better=[](const Hit& a,const Hit& b){return a.distance!=b.distance?a.distance<b.distance:a.key!=b.key?a.key<b.key:a.id<b.id;};
        std::vector<Hit> hits;
        std::vector<int> previous(q.size()+1),current(q.size()+1);
        // Complete scan of length-compatible keys, bounded top-K memory.
        // This is a correctness baseline, not a low-end latency guarantee.
        while(s.row()){
            auto key=s.text(0);auto word=unicode::utf8_to_utf32(key);
            std::iota(previous.begin(),previous.end(),0);
            for(size_t i=0;i<word.size();++i){
                current[0]=static_cast<int>(i+1);
                for(size_t j=1;j<=q.size();++j)current[j]=std::min({previous[j]+1,current[j-1]+1,previous[j-1]+(word[i]!=q[j-1])});
                previous.swap(current);
            }
            if(previous.back()<=max_distance){
                Hit hit{previous.back(),std::move(key),s.text(1)};
                if(hits.size()<static_cast<size_t>(bound(limit))){hits.push_back(std::move(hit));std::push_heap(hits.begin(),hits.end(),better);}
                else if(better(hit,hits.front())){std::pop_heap(hits.begin(),hits.end(),better);hits.back()=std::move(hit);std::push_heap(hits.begin(),hits.end(),better);}
            }
        }
        std::sort(hits.begin(),hits.end(),better);
        for(auto& h:hits)if(auto e=by_id(h.id))out.push_back({std::move(*e),h.distance});
        return out;
    }
    std::vector<CatalogTranslation> translations(std::string_view id,size_t limit)const {
        std::vector<CatalogTranslation> out;
        Statement s(db_,"SELECT target_language,source_language,translated,transliteration,sense FROM translations WHERE word_id=? "
                         "ORDER BY target_language,source_language,translated,transliteration,sense LIMIT ?");
        if(s.bind(1,id)&&s.bind_int(2,bound(limit)))while(s.row())out.push_back({s.text(0),s.text(1),s.text(2),s.text(3),s.text(4)});
        return out;
    }
    std::vector<CatalogSource> sources(std::string_view id,size_t limit)const {
        std::vector<CatalogSource> out;
        Statement s(db_,"SELECT source_language,page_title,page_url FROM word_sources WHERE word_id=? ORDER BY source_language,page_title LIMIT ?");
        if(s.bind(1,id)&&s.bind_int(2,bound(limit)))while(s.row())out.push_back({s.text(0),s.text(1),s.text(2)});
        return out;
    }
    size_t memory()const {
        size_t total=0;
        for(int op:{SQLITE_DBSTATUS_CACHE_USED,SQLITE_DBSTATUS_SCHEMA_USED,SQLITE_DBSTATUS_STMT_USED}){
            int current=0,high=0;if(sqlite3_db_status(db_,op,&current,&high,0)==SQLITE_OK&&current>0)total+=static_cast<size_t>(current);
        }
        return total;
    }
};
} // namespace lexicon::detail
