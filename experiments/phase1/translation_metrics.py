"""Literal and boundary-whitespace-normalized exact reference matching.

No case folding, punctuation changes, token substitution, internal whitespace
normalization or inference of semantic equivalence. Empty output is abstention.
"""
import unicodedata
def nfc(text):return unicodedata.normalize("NFC",text)
def exact_scores(output,reference):
    if not output or not output.strip():return False,False
    return nfc(output)==nfc(reference),nfc(output.strip())==nfc(reference.strip())
def self_test():
    assert exact_scores("Olá.","Olá. ")==(False,True)
    assert exact_scores("cafe\u0301","café")==(True,True)
    assert exact_scores("a  b","a b")==(False,False)
    assert exact_scores("Hello","hello")==(False,False)
    assert exact_scores("Hello.","Hello?")==(False,False)
    assert exact_scores(""," ")==(False,False)
    print("EXACT_METRIC_CONTRACT PASS")
if __name__=="__main__":self_test()
