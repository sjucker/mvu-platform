package ch.mvurdorf.platform.ui;

import com.vaadin.flow.dom.Element;
import com.vaadin.flow.js.JsDefinition;
import com.vaadin.flow.js.JsExpression;
import com.vaadin.flow.js.JsInvokers;

/**
 * Clipboard access, declared for the bundle so it works under a strict Content Security Policy.
 */
@JsDefinition
public interface ClipboardJs extends JsInvokers {

    /**
     * Copies the value of {@code field} when the element is clicked. The copy runs synchronously inside the
     * browser click gesture: Safari rejects clipboard writes that happen after a server round-trip.
     */
    @JsExpression("this.addEventListener('click', () => navigator.clipboard.writeText($0.value))")
    void copyValueOnClick(Element field);
}
