package dev.aums.blink.data.auth

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CasLoginParserTest {

    private val baseUrl = "https://aumsam.amrita.edu/cas/login?service=test".toHttpUrl()

    private val loginHtml = """
        <html><body>
        <form id="fm1" action="/cas/login?service=https%3A%2F%2Faumsam.amrita.edu%2Faums%2FJsp%2FCore_Common%2Findex.jsp%3Ftask%3Doff" method="post">
          <input id="username" type="text" name="username" />
          <input id="password" type="password" name="password" />
          <input type="hidden" name="execution" value="exec-token-123" />
          <input type="hidden" name="_eventId" value="submit" />
          <input type="submit" name="submit" value="LOGIN" />
        </form>
        </body></html>
    """.trimIndent()

    @Test
    fun parse_extractsActionAndHiddenFields() {
        val form = CasLoginParser.parse(loginHtml, baseUrl)
        assertNotNull(form)
        assertEquals(
            "https://aumsam.amrita.edu/cas/login?service=https%3A%2F%2Faumsam.amrita.edu%2Faums%2FJsp%2FCore_Common%2Findex.jsp%3Ftask%3Doff",
            form!!.actionUrl,
        )
        assertEquals("exec-token-123", form.fields["execution"])
        assertEquals("submit", form.fields["_eventId"])
        assertEquals("LOGIN", form.fields["submit"])
        assertFalse(form.fields.containsKey("username"))
        assertFalse(form.fields.containsKey("password"))
    }

    @Test
    fun parse_addsDefaultSubmitFieldsWhenMissing() {
        val html = """
            <form id="fm1" action="/cas/login" method="post">
              <input name="username" />
              <input name="password" />
              <input type="hidden" name="execution" value="abc" />
            </form>
        """.trimIndent()

        val form = CasLoginParser.parse(html, baseUrl)
        assertNotNull(form)
        assertEquals("submit", form!!.fields["_eventId"])
        assertEquals("LOGIN", form.fields["submit"])
    }

    @Test
    fun parse_fallsBackToAnyFormContainingUsername() {
        val html = """
            <form action="/cas/login" method="post">
              <input name="username" />
              <input name="password" />
            </form>
        """.trimIndent()

        val form = CasLoginParser.parse(html, baseUrl)
        assertNotNull(form)
        assertEquals("https://aumsam.amrita.edu/cas/login", form!!.actionUrl)
    }

    @Test
    fun parse_returnsNullWhenPortalMarkupChanges() {
        assertNull(CasLoginParser.parse("<html><body>Maintenance</body></html>", baseUrl))

        val broken = """
            <form id="fm1" action="/cas/login">
              <input name="username" />
            </form>
        """.trimIndent()
        assertNull(CasLoginParser.parse(broken, baseUrl))
    }

    @Test
    fun hasInvalidCredentials_matchesCasErrorPage() {
        assertTrue(CasLoginParser.hasInvalidCredentials("<div class='alert'>Invalid credentials.</div>"))
        assertTrue(CasLoginParser.hasInvalidCredentials("INVALID CREDENTIALS"))
        assertFalse(CasLoginParser.hasInvalidCredentials("<form id='fm1'></form>"))
    }

    @Test
    fun hasLoginForm_detectsCasPage() {
        assertTrue(CasLoginParser.hasLoginForm(loginHtml))
        assertFalse(CasLoginParser.hasLoginForm("<html><body>Student dashboard</body></html>"))
    }

    @Test
    fun hasSessionConflict_matchesOnlySpecificPhrases() {
        assertTrue(
            CasLoginParser.hasSessionConflict(
                "<p>This account is already logged in on another device.</p>",
            ),
        )
        assertTrue(
            CasLoginParser.hasSessionConflict(
                "<div>Your session has been terminated because of a concurrent session.</div>",
            ),
        )
        assertFalse(
            CasLoginParser.hasSessionConflict(
                "<html><body><h1>AUMS</h1><p>Welcome to the student portal.</p></body></html>",
            ),
        )
        // A normal logout link mentions "session" but is not a conflict.
        assertFalse(
            CasLoginParser.hasSessionConflict(
                "<a href='/logout'>End session</a>",
            ),
        )
    }

    @Test
    fun portalEndpoints_buildsServiceEncodedLoginUrl() {
        val loginUrl = PortalEndpoints.casLoginUrl
        assertEquals("aumsam.amrita.edu", loginUrl.host)
        assertEquals("/cas/login", loginUrl.encodedPath)
        assertEquals(PortalEndpoints.portalHomeUrl.toString(), loginUrl.queryParameter("service"))
        assertTrue(PortalEndpoints.isCasLoginUrl(loginUrl))
        assertFalse(PortalEndpoints.isCasLoginUrl(PortalEndpoints.portalHomeUrl))
    }
}
