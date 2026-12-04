"""Synthetic diagnostic contract tests, not linguistic evaluation."""
import subprocess,unittest
from unittest.mock import patch
from bengali_unambiguous_transfer import invoke,ToolFailure,self_test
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
 def test_success(self):
  with patch("bengali_unambiguous_transfer.subprocess.run",return_value=subprocess.CompletedProcess(["stage"],0,"output","")):
   self.assertEqual(invoke(["stage"],"input"),"output")
if __name__=="__main__":unittest.main()
