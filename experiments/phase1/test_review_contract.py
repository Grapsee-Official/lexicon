"""Synthetic mechanics only: never represent fixture values as human scores."""
import csv,json,tempfile,unittest
from pathlib import Path
from score_blind_review import score
class ReviewContract(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory();self.addCleanup(self.tmp.cleanup);self.root=Path(self.tmp.name)
  self.entries=[{"review_id":"fixture-1","source_text":"source","reference":"reference","output":"candidate","dataset":"synthetic","engine":"fixture","source":"en","target":"bn"},{"review_id":"fixture-2","source_text":"other","reference":"reference2","output":"","dataset":"synthetic","engine":"fixture","source":"en","target":"bn"}]
  self.key=self.root/"key.json";self.key.write_text(json.dumps(self.entries))
 def write(self,name,reviewer,filled=True,alter=False):
  path=self.root/name
  fields=["review_id","source_text","reference","candidate","reviewer_id","adequacy_1_to_5","grammar_1_to_5","naturalness_1_to_5","meaning_error","notes"]
  with path.open("w",newline="") as f:
   w=csv.DictWriter(f,fieldnames=fields);w.writeheader()
   for e in self.entries:
    value="3" if filled and e["output"] else ""
    w.writerow({"review_id":e["review_id"],"source_text":e["source_text"],"reference":e["reference"],"candidate":"altered" if alter else e["output"],"reviewer_id":reviewer,"adequacy_1_to_5":value,"grammar_1_to_5":value,"naturalness_1_to_5":value})
  return path
 def test_valid_fixture(self):
  result=score(self.key,self.write("a.csv","fixture-A"),self.write("b.csv","fixture-B"))
  g=result["groups"]["synthetic/fixture/en/bn"]
  self.assertEqual(g["emitted_reviewed"],1);self.assertEqual(g["abstentions"],1)
 def test_blank_ratings_rejected(self):
  with self.assertRaises(ValueError):score(self.key,self.write("a.csv","fixture-A",False),self.write("b.csv","fixture-B"))
 def test_same_reviewer_rejected(self):
  with self.assertRaises(ValueError):score(self.key,self.write("a.csv","same"),self.write("b.csv","same"))
 def test_payload_edit_rejected(self):
  with self.assertRaises(ValueError):score(self.key,self.write("a.csv","fixture-A",alter=True),self.write("b.csv","fixture-B"))
if __name__=="__main__":unittest.main()
