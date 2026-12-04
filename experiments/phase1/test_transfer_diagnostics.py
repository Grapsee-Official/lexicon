"""Synthetic diagnostic contract tests, not linguistic evaluation."""
import subprocess,unittest
from unittest.mock import patch
from bengali_unambiguous_transfer import invoke,ToolFailure,self_test,validate_transfer_stream,Abstain,translate
from audit_bengali_transfer_stages import classify_bilingual
from pathlib import Path
class TransferDiagnostics(unittest.TestCase):
 def test_ambiguity_parser(self):self_test()
 def test_crash_preserves_exact_input_and_output(self):
  with patch("bengali_unambiguous_transfer.subprocess.run",return_value=subprocess.CompletedProcess(["apertium-postchunk"],-11,"partial","diagnostic")):
   with self.assertRaises(ToolFailure) as cm:invoke(["apertium-postchunk","rule.xml","rule.bin"],"^chunk{^word<n>$}$")
   d=cm.exception.detail
   self.assertEqual(d["returncode"],-11);self.assertEqual(d["stage_input"],"^chunk{^word<n>$}$")
   self.assertEqual(d["partial_stdout"],"partial");self.assertEqual(d["stage"],"apertium-postchunk")
 def test_timeout_is_engine_error(self):
  with patch("bengali_unambiguous_transfer.subprocess.run",side_effect=subprocess.TimeoutExpired("stage",30)):
   with self.assertRaises(ToolFailure) as cm:invoke(["stage"],"input")
   self.assertEqual(cm.exception.detail["returncode"],"timeout")
 def test_valid_nested_chunks(self):
  text="^nom<SN><sg>{^Tom<np><2>$}$ ^default<default>{^believe<vblex><inf>$}$[]"
  self.assertEqual(validate_transfer_stream(text),text)
  self.assertEqual(validate_transfer_stream("^word<n>$ [ ]"),"^word<n>$ [ ]")
 def test_historical_crash_input_shapes(self):
  # Minimized structural reproductions from the three held-out failures,
  # run 47298616473, artifact 15823705597. No sentence-specific exception.
  for stream in (
   "^default<default>{^believe<vblex><ft><imp><p2><infml/trust<vblex><ft><imp><p2><infml$}$",
   "^default<default>{^হ<vblex><inf$}$",
   "^default<default>{^@can<vaux><pres>$}$",
   "^default<default>{^@would<vaux><inf>$}$",
  ):
   with self.subTest(stream=stream):
    with self.assertRaises(Abstain):validate_transfer_stream(stream)
 def test_generic_invalid_boundaries(self):
  for stream in ("^a<n<b>$","^a<n>","^a<n>$}", "^a<n/b<n>$","^*unknown$","^a<n>{^b<n>$","[unclosed"):
   with self.subTest(stream=stream):
    with self.assertRaises(Abstain):validate_transfer_stream(stream)
 def test_bilingual_diagnostics(self):
  units=classify_bilingual("^book<n>/বই<n>$ ^read<vblex>/পড়<vblex>/পাঠ<vblex>$ ^x/@x$ ^y$")
  self.assertEqual([u["classification"] for u in units],["unique_target","multiple_targets","unknown_target","missing_target"])
 def test_observation_does_not_allow_invalid_stream(self):
  fixture="^default<default>{^@can<vaux><pres>$}$"
  args=["encoded","^book/book<n>$","^book<n>$",fixture]
  trace={}
  with patch("bengali_unambiguous_transfer.invoke",side_effect=args) as call:
   self.assertEqual(translate("en","bn","book",Path("."),Path("."),trace),("","transfer_unresolved_lexeme"))
  self.assertEqual(trace["t1x"],fixture)
  self.assertEqual(call.call_count,4)
  self.assertNotIn("t2x",trace)
 def test_success(self):
  with patch("bengali_unambiguous_transfer.subprocess.run",return_value=subprocess.CompletedProcess(["stage"],0,"output","")):
   self.assertEqual(invoke(["stage"],"input"),"output")
if __name__=="__main__":unittest.main()
