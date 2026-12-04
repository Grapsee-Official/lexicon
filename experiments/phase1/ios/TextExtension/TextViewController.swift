import UIKit
import UniformTypeIdentifiers

final class TextViewController: UIViewController {
    private let engine = EmbeddedLookup()
    private let titleLabel = UILabel()
    private let resultLabel = UILabel()
    private let returnButton = UIButton(type:.system)
    private var explicitResult: String?

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .systemBackground
        titleLabel.text = "Lexora — Phase 1 text experiment"
        titleLabel.font = .preferredFont(forTextStyle:.headline)
        titleLabel.numberOfLines = 0
        resultLabel.numberOfLines = 0
        resultLabel.text = "Waiting for host-provided text."
        returnButton.setTitle("Return lookup result",for:.normal)
        returnButton.isEnabled = false
        returnButton.addTarget(self,action:#selector(returnResult),for:.touchUpInside)
        let close = UIButton(type:.system)
        close.setTitle("Close",for:.normal)
        close.addTarget(self,action:#selector(closeExtension),for:.touchUpInside)
        let stack = UIStackView(arrangedSubviews:[titleLabel,resultLabel,returnButton,close])
        stack.axis = .vertical
        stack.spacing = 16
        stack.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(stack)
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo:view.safeAreaLayoutGuide.leadingAnchor,constant:16),
            stack.trailingAnchor.constraint(equalTo:view.safeAreaLayoutGuide.trailingAnchor,constant:-16),
            stack.topAnchor.constraint(equalTo:view.safeAreaLayoutGuide.topAnchor,constant:16)
        ])
        receiveHostText()
    }

    private func receiveHostText() {
        let providers = (extensionContext?.inputItems ?? []).compactMap { $0 as? NSExtensionItem }
            .flatMap { $0.attachments ?? [] }
        let identifiers = [UTType.plainText.identifier,UTType.text.identifier]
        for provider in providers {
            for identifier in identifiers where provider.hasItemConformingToTypeIdentifier(identifier) {
                provider.loadItem(forTypeIdentifier:identifier,options:nil) { [weak self] item,error in
                    let incoming: String?
                    if error != nil { incoming = nil }
                    else if let s = item as? String { incoming = s }
                    else if let s = item as? NSAttributedString { incoming = s.string }
                    else if let bytes = item as? Data, bytes.count <= 32768 { incoming = String(data:bytes,encoding:.utf8) }
                    else { incoming = nil } // Do not read arbitrary file URLs.
                    DispatchQueue.main.async {
                        guard let self else { return }
                        guard let incoming else { self.resultLabel.text = "Host did not supply readable plain text."; return }
                        self.presentText(String(incoming.prefix(4096)))
                    }
                }
                return
            }
        }
        if let text = (extensionContext?.inputItems ?? []).compactMap({ ($0 as? NSExtensionItem)?.attributedContentText?.string }).first {
            presentText(String(text.prefix(4096)))
        } else {
            resultLabel.text = "No supported text supplied by this host."
        }
    }

    private func presentText(_ text: String) {
        guard let value = engine.lookup(text) else {
            resultLabel.text = "Received \(text.count) characters. No exact entry in the embedded sample. Full passage translation is not implemented."
            return
        }
        let output = ([value.word] + value.definitions + value.synonyms).joined(separator:"\n")
        resultLabel.text = output
        explicitResult = output
        returnButton.isEnabled = true
    }

    @objc private func returnResult() {
        guard let result = explicitResult else { return }
        let item = NSExtensionItem()
        item.attachments = [NSItemProvider(object:result as NSString)]
        // The host decides whether to accept or display this returned item.
        extensionContext?.completeRequest(returningItems:[item],completionHandler:nil)
    }
    @objc private func closeExtension() {
        extensionContext?.completeRequest(returningItems:[],completionHandler:nil)
    }
}
