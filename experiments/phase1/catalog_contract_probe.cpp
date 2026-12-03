#include "lexicon/engine.hpp"
#include <sqlite3.h>
#include <filesystem>
#include <iostream>
#include <string>
int main(int argc, char** argv) {
  if (argc != 2) return 2;
  std::filesystem::path dir(argv[1]);
  sqlite3* db = nullptr;
  if (sqlite3_open_v2((dir/"lexicon.sqlite").string().c_str(), &db, SQLITE_OPEN_READONLY, nullptr) != SQLITE_OK) {
    if (db) sqlite3_close(db);
    return 3;
  }
  sqlite3_stmt* stmt = nullptr;
  if (sqlite3_prepare_v2(db, "SELECT count(*) FROM words", -1, &stmt, nullptr) != SQLITE_OK) { sqlite3_close(db); return 4; }
  if (sqlite3_step(stmt) != SQLITE_ROW) { sqlite3_finalize(stmt); sqlite3_close(db); return 5; }
  auto rows=sqlite3_column_int64(stmt,0);
  sqlite3_finalize(stmt); sqlite3_close(db);
  bool sidecars=std::filesystem::exists(dir/"lexicon.ht") && std::filesystem::exists(dir/"lexicon.dawg");
  lexicon::LexiconEngine engine;
  bool loaded=engine.load_database(dir.string());
  lexicon::LexiconEngine embedded;
  bool control=embedded.load_database(":embedded:");
  std::cout<<"{\"sqlite_readonly_rows\":"<<rows<<",\"both_legacy_sidecars_present\":"<<(sidecars?"true":"false")<<",\"engine_load_catalog\":"<<(loaded?"true":"false")<<",\"embedded_control\":"<<(control?"true":"false")<<"}\n";
  // Nonzero is a diagnostic infrastructure failure; false catalog load is reported as incompatibility.
  return rows>0 && control ? 0 : 6;
}
