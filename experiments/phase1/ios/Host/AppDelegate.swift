import UIKit

@main
final class AppDelegate: UIResponder, UIApplicationDelegate {
    var window:UIWindow?
    func application(_ application:UIApplication,
                     didFinishLaunchingWithOptions launchOptions:[UIApplication.LaunchOptionsKey:Any]?)->Bool {
        let window=UIWindow(frame:UIScreen.main.bounds)
        window.rootViewController=HostController()
        window.makeKeyAndVisible()
        self.window=window
        return true
    }
}
final class HostController:UIViewController {
    private let textField=UITextField()
    override func viewDidLoad(){
        super.viewDidLoad()
        view.backgroundColor = .systemBackground
        let label=UILabel();label.numberOfLines=0
        label.text="Isolated extension test host. Select text or share it. Keyboard must be enabled in Settings."
        textField.text="Solitude"
        textField.borderStyle = .roundedRect
        let secure=UITextField();secure.isSecureTextEntry=true
        secure.placeholder="Secure field (system keyboard only)"
        secure.borderStyle = .roundedRect
        let button=UIButton(type:.system);button.setTitle("Share sample text",for:.normal)
        button.addTarget(self,action:#selector(share),for:.touchUpInside)
        let stack=UIStackView(arrangedSubviews:[label,textField,secure,button])
        stack.axis = .vertical;stack.spacing=16;stack.translatesAutoresizingMaskIntoConstraints=false
        view.addSubview(stack)
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo:view.safeAreaLayoutGuide.leadingAnchor,constant:16),
            stack.trailingAnchor.constraint(equalTo:view.safeAreaLayoutGuide.trailingAnchor,constant:-16),
            stack.topAnchor.constraint(equalTo:view.safeAreaLayoutGuide.topAnchor,constant:16)
        ])
    }
    @objc private func share(){
        let sheet=UIActivityViewController(activityItems:[textField.text ?? ""],applicationActivities:nil)
        sheet.popoverPresentationController?.sourceView=view
        present(sheet,animated:true)
    }
}
