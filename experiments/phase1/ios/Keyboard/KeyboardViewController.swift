import UIKit

final class KeyboardViewController: UIInputViewController {
    private let engine = EmbeddedLookup()
    private let message = UILabel()
    private let insertion = UIButton(type:.system)
    private var candidate: String?
    private var targetBengali = false

    override func viewDidLoad() {
        super.viewDidLoad()
        message.numberOfLines = 3
        message.font = .preferredFont(forTextStyle:.caption1)
        message.text = "Phase 1: type a starter word with the system keyboard, then switch here."
        let lookup = makeButton("Lookup",#selector(lookupWord))
        let language = makeButton("EN / BN",#selector(switchLanguage))
        let space = makeButton("Space",#selector(insertSpace))
        let backspace = makeButton("Delete",#selector(deleteChar))
        let globe = makeButton("Next keyboard",#selector(nextKeyboard))
        insertion.setTitle("Insert suggestion",for:.normal)
        insertion.addTarget(self,action:#selector(insertCandidate),for:.touchUpInside)
        insertion.isEnabled = false
        let row = UIStackView(arrangedSubviews:[lookup,language,insertion])
        row.distribution = .fillEqually
        let row2 = UIStackView(arrangedSubviews:[space,backspace,globe])
        row2.distribution = .fillEqually
        let stack = UIStackView(arrangedSubviews:[message,row,row2])
        stack.axis = .vertical
        stack.spacing = 6
        stack.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(stack)
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo:view.leadingAnchor,constant:8),
            stack.trailingAnchor.constraint(equalTo:view.trailingAnchor,constant:-8),
            stack.topAnchor.constraint(equalTo:view.topAnchor,constant:8),
            stack.bottomAnchor.constraint(lessThanOrEqualTo:view.bottomAnchor,constant:-8)
        ])
    }
    private func makeButton(_ title:String,_ action:Selector)->UIButton {
        let b=UIButton(type:.system)
        b.setTitle(title,for:.normal)
        b.addTarget(self,action:action,for:.touchUpInside)
        return b
    }
    @objc private func switchLanguage() {
        targetBengali.toggle()
        clearCandidate()
        message.text = targetBengali ? "Bengali lexical equivalent mode" : "English definition/synonym mode"
    }
    @objc private func lookupWord() {
        clearCandidate()
        // Only bounded context provided by the host to the active keyboard,
        // and only after an explicit tap. No collection or background capture.
        guard let context = textDocumentProxy.documentContextBeforeInput,
              let last = context.suffix(256).split(whereSeparator:{ $0.isWhitespace }).last else {
            message.text = "No editable context provided by the host."
            return
        }
        let word = String(last).trimmingCharacters(in:.punctuationCharacters)
        if targetBengali {
            candidate = engine.curatedBengali(word)
            message.text = candidate ?? "No curated Bengali equivalent in this sample."
        } else if let entry = engine.lookup(word) {
            candidate = entry.synonyms.first
            message.text = entry.definitions.first ?? "No definition."
            if let candidate { message.text = (message.text ?? "") + "\nSynonym: " + candidate }
        } else {
            message.text = "No exact starter entry."
        }
        insertion.isEnabled = candidate != nil
    }
    private func clearCandidate() { candidate = nil; insertion.isEnabled = false }
    @objc private func insertCandidate() {
        guard let candidate else { return }
        textDocumentProxy.insertText(" " + candidate)
        clearCandidate()
    }
    @objc private func insertSpace() { textDocumentProxy.insertText(" "); clearCandidate() }
    @objc private func deleteChar() { textDocumentProxy.deleteBackward(); clearCandidate() }
    @objc private func nextKeyboard() { clearCandidate(); advanceToNextInputMode() }
    override func textDidChange(_ textInput:UITextInput?) {
        super.textDidChange(textInput)
        clearCandidate()
    }
}
