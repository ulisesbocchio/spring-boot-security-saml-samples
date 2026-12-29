package com.github.ulisesbocchio.demo;

import com.github.ulisesbocchio.spring.boot.security.saml.test.InMemorySamlTestIdp;
import com.github.ulisesbocchio.spring.boot.security.saml.test.SamlTestCredentials;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import net.shibboleth.shared.xml.SerializeSupport;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.xml.io.Marshaller;
import org.opensaml.saml.common.SAMLVersion;
import org.opensaml.saml.saml2.core.Issuer;
import org.opensaml.saml.saml2.core.LogoutResponse;
import org.opensaml.saml.saml2.core.Status;
import org.opensaml.saml.saml2.core.StatusCode;
import org.opensaml.security.x509.BasicX509Credential;
import org.opensaml.xmlsec.keyinfo.KeyInfoGenerator;
import org.opensaml.xmlsec.keyinfo.impl.X509KeyInfoGeneratorFactory;
import org.opensaml.xmlsec.signature.Signature;
import org.opensaml.xmlsec.signature.support.SignatureConstants;
import org.opensaml.xmlsec.signature.support.Signer;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

/**
 * Embedded loopback-only HTTP SAML 2.0 Identity Provider backed by {@link InMemorySamlTestIdp}
 * for interactive local browser testing and automated Playwright E2E tests.
 * <p>
 * Speaks real SAML 2.0 HTTP-POST and HTTP-Redirect {@code AuthnRequest} bindings, renders a login
 * confirmation page, returns auto-submitting signed (and optionally AES-256-GCM/RSA-OAEP encrypted)
 * {@code SAMLResponse} forms, and completes Single Logout ({@code LogoutRequest} -> signed
 * {@code LogoutResponse}) while recording the received {@code NameID}.
 */
public final class LocalHttpSamlIdpServer implements AutoCloseable {

    private static final int MAX_INFLATED_BYTES = 1024 * 1024;

    private final HttpServer server;
    private final String baseUrl;
    private final InMemorySamlTestIdp oktaIdp;
    private final InMemorySamlTestIdp entraIdp;
    private final X509Certificate spEncryptionCertificate;
    private final Map<String, PendingAuthn> pendingAuthns = new ConcurrentHashMap<>();
    private final AtomicReference<String> lastSloNameId = new AtomicReference<>("NONE");

    private record PendingAuthn(
            String idpKey,
            String requestId,
            String acsUrl,
            String relayState) {}

    public LocalHttpSamlIdpServer(int requestedPort, X509Certificate spEncryptionCertificate) throws IOException {
        this.spEncryptionCertificate = Objects.requireNonNull(
                spEncryptionCertificate, "spEncryptionCertificate must not be null");
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", requestedPort), 0);
        int actualPort = server.getAddress().getPort();
        this.baseUrl = "http://127.0.0.1:" + actualPort;

        this.oktaIdp = new InMemorySamlTestIdp(
                baseUrl + "/idp/okta",
                baseUrl + "/idp/okta/sso",
                baseUrl + "/idp/okta/slo",
                SamlTestCredentials.generateRsa("CN=okta-demo-idp"));
        this.entraIdp = new InMemorySamlTestIdp(
                baseUrl + "/idp/entra",
                baseUrl + "/idp/entra/sso",
                baseUrl + "/idp/entra/slo",
                SamlTestCredentials.generateRsa("CN=entra-demo-idp"));

        server.createContext("/idp/okta/sso", ex -> handleSso(ex, "okta"));
        server.createContext("/idp/entra/sso", ex -> handleSso(ex, "entra"));
        server.createContext("/idp/login", this::handleLoginSubmit);
        server.createContext("/idp/okta/slo", ex -> handleSlo(ex, oktaIdp));
        server.createContext("/idp/entra/slo", ex -> handleSlo(ex, entraIdp));
        server.start();
    }

    public String baseUrl() {
        return baseUrl;
    }

    public InMemorySamlTestIdp oktaIdp() {
        return oktaIdp;
    }

    public InMemorySamlTestIdp entraIdp() {
        return entraIdp;
    }

    public String lastSloNameId() {
        return lastSloNameId.get();
    }

    public void resetLastSloNameId() {
        lastSloNameId.set("NONE");
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private void handleSso(HttpExchange ex, String idpKey) throws IOException {
        try {
            Map<String, String> params;
            String binding;
            String xml;
            if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
                binding = "HTTP-POST";
                params = parseForm(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                String samlRequest = params.get("SAMLRequest");
                if (samlRequest == null || samlRequest.isBlank()) {
                    sendHtml(ex, 400, "Missing SAMLRequest parameter");
                    return;
                }
                xml = new String(Base64.getDecoder().decode(samlRequest), StandardCharsets.UTF_8);
            } else {
                binding = "HTTP-Redirect";
                params = parseForm(ex.getRequestURI().getRawQuery());
                String samlRequest = params.get("SAMLRequest");
                if (samlRequest == null || samlRequest.isBlank()) {
                    sendHtml(ex, 400, "Missing SAMLRequest query parameter");
                    return;
                }
                xml = inflateRedirectRequest(samlRequest);
            }

            Document doc = parseXml(xml);
            Element root = doc.getDocumentElement();
            String requestId = root.getAttribute("ID");
            String forceAuthn = root.getAttribute("ForceAuthn");
            String acsUrl = root.getAttribute("AssertionConsumerServiceURL");
            if (acsUrl == null || acsUrl.isBlank()) {
                sendHtml(ex, 400, "Missing AssertionConsumerServiceURL in AuthnRequest");
                return;
            }
            if (!isLocalLoopbackHttpUrl(acsUrl)) {
                sendHtml(ex, 400, "Refusing non-loopback AssertionConsumerServiceURL");
                return;
            }

            NodeList issuers = doc.getElementsByTagNameNS("*", "Issuer");
            String issuer = issuers.getLength() > 0 ? issuers.item(0).getTextContent().trim() : "";
            String relayState = params.getOrDefault("RelayState", "");

            String token = UUID.randomUUID().toString();
            pendingAuthns.put(token, new PendingAuthn(idpKey, requestId, acsUrl, relayState));

            String html = """
                    <!DOCTYPE html>
                    <html><body>
                    <h1>Mock SAML2 IdP Login (%s)</h1>
                    <p id="binding">Binding: %s</p>
                    <p id="req-issuer">AuthnRequest Issuer: %s</p>
                    <p id="req-force-authn">ForceAuthn: %s</p>
                    <p id="req-acs">ACS URL: %s</p>
                    <form method="post" action="/idp/login">
                      <input type="hidden" name="token" value="%s"/>
                      <button id="idp-signin-btn" type="submit">Sign in as alice@example.org</button>
                    </form>
                    </body></html>
                    """.formatted(
                    escapeHtml(idpKey), escapeHtml(binding), escapeHtml(issuer),
                    escapeHtml(forceAuthn), escapeHtml(acsUrl), escapeHtml(token));
            sendHtml(ex, 200, html);
        } catch (Exception e) {
            sendHtml(ex, 500, "<pre>" + escapeHtml(e.toString()) + "</pre>");
        }
    }

    private void handleLoginSubmit(HttpExchange ex) throws IOException {
        try {
            Map<String, String> params = parseForm(
                    new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String token = params.get("token");
            PendingAuthn pending = token != null ? pendingAuthns.remove(token) : null;
            if (pending == null) {
                sendHtml(ex, 400, "Invalid or expired login token");
                return;
            }

            InMemorySamlTestIdp idp = "okta".equals(pending.idpKey()) ? oktaIdp : entraIdp;
            String spBase = extractOrigin(pending.acsUrl());
            String spEntityId = spBase + "/saml2/service-provider-metadata/" + pending.idpKey();
            var builder = idp.responseBuilder()
                    .nameId("opaque-sub-42")
                    .audience(spEntityId)
                    .destination(pending.acsUrl())
                    .inResponseTo(pending.requestId())
                    .attribute("email", "alice@example.org")
                    .attribute("groups", "admins", "developers");
            if ("okta".equals(pending.idpKey())) {
                builder.encryptAssertionFor(spEncryptionCertificate);
            }
            String samlResponse = builder.buildBase64();

            String relayInput = pending.relayState().isEmpty()
                    ? ""
                    : "<input type='hidden' name='RelayState' value='" + escapeHtml(pending.relayState()) + "'/>";
            String html = """
                    <!DOCTYPE html>
                    <html><body onload="document.forms[0].submit()">
                    <form method="post" action="%s">
                      <input type="hidden" name="SAMLResponse" value="%s"/>
                      %s
                      <noscript><button type="submit">Continue</button></noscript>
                    </form>
                    </body></html>
                    """.formatted(escapeHtml(pending.acsUrl()), escapeHtml(samlResponse), relayInput);
            sendHtml(ex, 200, html);
        } catch (Exception e) {
            sendHtml(ex, 500, "<pre>" + escapeHtml(e.toString()) + "</pre>");
        }
    }

    private void handleSlo(HttpExchange ex, InMemorySamlTestIdp idp) throws IOException {
        try {
            Map<String, String> params = parseForm(
                    new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String samlRequest = params.get("SAMLRequest");
            if (samlRequest == null || samlRequest.isBlank()) {
                sendHtml(ex, 400, "Missing SAMLRequest parameter");
                return;
            }
            String xml = new String(Base64.getDecoder().decode(samlRequest), StandardCharsets.UTF_8);
            Document doc = parseXml(xml);
            String reqId = doc.getDocumentElement().getAttribute("ID");

            NodeList nameIds = doc.getElementsByTagNameNS("*", "NameID");
            String nameId = nameIds.getLength() > 0 ? nameIds.item(0).getTextContent().trim() : "MISSING";
            lastSloNameId.set(nameId);

            NodeList issuers = doc.getElementsByTagNameNS("*", "Issuer");
            String spIssuer = issuers.getLength() > 0 ? issuers.item(0).getTextContent().trim() : "";
            if (!isLocalLoopbackHttpUrl(spIssuer)) {
                sendHtml(ex, 400, "Unable to determine local SP SLO callback URL from LogoutRequest Issuer");
                return;
            }
            String destination = extractOrigin(spIssuer) + "/logout/saml2/slo";

            String samlResponse = buildSignedLogoutResponseBase64(idp, reqId, destination);
            String relayState = params.getOrDefault("RelayState", "");
            String relayInput = relayState.isEmpty()
                    ? ""
                    : "<input type='hidden' name='RelayState' value='" + escapeHtml(relayState) + "'/>";
            String html = """
                    <!DOCTYPE html>
                    <html><body onload="document.forms[0].submit()">
                    <form method="post" action="%s">
                      <input type="hidden" name="SAMLResponse" value="%s"/>
                      %s
                      <noscript><button type="submit">Continue</button></noscript>
                    </form>
                    </body></html>
                    """.formatted(escapeHtml(destination), escapeHtml(samlResponse), relayInput);
            sendHtml(ex, 200, html);
        } catch (Exception e) {
            sendHtml(ex, 500, "<pre>" + escapeHtml(e.toString()) + "</pre>");
        }
    }

    private static String buildSignedLogoutResponseBase64(
            InMemorySamlTestIdp idp, String inResponseTo, String destination) throws Exception {
        LogoutResponse resp = (LogoutResponse) XMLObjectProviderRegistrySupport.getBuilderFactory()
                .getBuilder(LogoutResponse.DEFAULT_ELEMENT_NAME)
                .buildObject(LogoutResponse.DEFAULT_ELEMENT_NAME);
        resp.setID("_" + UUID.randomUUID());
        resp.setVersion(SAMLVersion.VERSION_20);
        resp.setIssueInstant(Instant.now());
        resp.setInResponseTo(inResponseTo);
        resp.setDestination(destination);

        Issuer issuer = (Issuer) XMLObjectProviderRegistrySupport.getBuilderFactory()
                .getBuilder(Issuer.DEFAULT_ELEMENT_NAME)
                .buildObject(Issuer.DEFAULT_ELEMENT_NAME);
        issuer.setValue(idp.entityId());
        resp.setIssuer(issuer);

        Status status = (Status) XMLObjectProviderRegistrySupport.getBuilderFactory()
                .getBuilder(Status.DEFAULT_ELEMENT_NAME)
                .buildObject(Status.DEFAULT_ELEMENT_NAME);
        StatusCode code = (StatusCode) XMLObjectProviderRegistrySupport.getBuilderFactory()
                .getBuilder(StatusCode.DEFAULT_ELEMENT_NAME)
                .buildObject(StatusCode.DEFAULT_ELEMENT_NAME);
        code.setValue(StatusCode.SUCCESS);
        status.setStatusCode(code);
        resp.setStatus(status);

        BasicX509Credential signingCred = new BasicX509Credential(
                idp.credentials().certificate(), idp.credentials().privateKey());
        Signature sig = (Signature) XMLObjectProviderRegistrySupport.getBuilderFactory()
                .getBuilder(Signature.DEFAULT_ELEMENT_NAME)
                .buildObject(Signature.DEFAULT_ELEMENT_NAME);
        sig.setSigningCredential(signingCred);
        sig.setSignatureAlgorithm(SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256);
        sig.setCanonicalizationAlgorithm(SignatureConstants.ALGO_ID_C14N_EXCL_OMIT_COMMENTS);
        X509KeyInfoGeneratorFactory keyInfoFactory = new X509KeyInfoGeneratorFactory();
        keyInfoFactory.setEmitEntityCertificate(true);
        KeyInfoGenerator gen = keyInfoFactory.newInstance();
        sig.setKeyInfo(gen.generate(signingCred));
        resp.setSignature(sig);

        Marshaller marshaller = XMLObjectProviderRegistrySupport.getMarshallerFactory().getMarshaller(resp);
        Element el = marshaller.marshall(resp);
        Signer.signObject(resp.getSignature());
        String xml = SerializeSupport.nodeToString(el);
        return Base64.getEncoder().encodeToString(xml.getBytes(StandardCharsets.UTF_8));
    }

    private static boolean isLocalLoopbackHttpUrl(String value) {
        try {
            URI uri = URI.create(value);
            if (!"http".equalsIgnoreCase(uri.getScheme())) {
                return false;
            }
            String host = uri.getHost();
            return "127.0.0.1".equals(host)
                    || "localhost".equalsIgnoreCase(host)
                    || "::1".equals(host)
                    || "[::1]".equals(host);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static String extractOrigin(String url) {
        URI uri = URI.create(url);
        int port = uri.getPort();
        return uri.getScheme() + "://" + uri.getHost() + (port != -1 ? ":" + port : "");
    }

    private static String inflateRedirectRequest(String base64) throws IOException {
        byte[] compressed = Base64.getDecoder().decode(base64);
        Inflater inflater = new Inflater(true);
        try (InflaterInputStream iis = new InflaterInputStream(new ByteArrayInputStream(compressed), inflater);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = iis.read(buf)) != -1) {
                total += n;
                if (total > MAX_INFLATED_BYTES) {
                    throw new IOException("Inflated SAMLRequest exceeds " + MAX_INFLATED_BYTES + " bytes");
                }
                out.write(buf, 0, n);
            }
            return out.toString(StandardCharsets.UTF_8);
        } finally {
            inflater.end();
        }
    }

    private static Document parseXml(String xml) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setNamespaceAware(true);
        dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return dbf.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    private static Map<String, String> parseForm(String body) {
        Map<String, String> map = new LinkedHashMap<>();
        if (body == null || body.isEmpty()) {
            return map;
        }
        for (String pair : body.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                map.put(
                        URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8),
                        URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8));
            }
        }
        return map;
    }

    private static void sendHtml(HttpExchange ex, int status, String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    static String escapeHtml(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
