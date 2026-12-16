package ch.mvurdorf.platform.security;

import com.vaadin.flow.component.page.PendingJavaScriptResult;
import com.vaadin.flow.js.JsDefinition;
import com.vaadin.flow.js.JsDefinitionImport;
import com.vaadin.flow.js.JsExpression;
import com.vaadin.flow.js.JsInvokers;

/**
 * Calls the WebAuthn ceremonies exported by {@code passkey.ts}. Importing the module here also loads it with the
 * views that use {@link PasskeyService}, so they need no {@code @JsModule}.
 */
@JsDefinition
@JsDefinitionImport(from = "./passkey.ts", exports = {"isSupported", "login", "register"})
public interface PasskeyJs extends JsInvokers {

    @JsExpression("return isSupported()")
    PendingJavaScriptResult isSupported();

    @JsExpression("return login($0, $1)")
    PendingJavaScriptResult login(String csrfHeader, String csrfToken);

    @JsExpression("return register($0, $1, $2)")
    PendingJavaScriptResult register(String csrfHeader, String csrfToken, String label);
}
