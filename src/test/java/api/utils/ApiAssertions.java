package api.utils;

import api.config.ConfigManager;
import io.restassured.response.Response;
import org.hamcrest.Matcher;
import org.testng.Assert;

import java.util.concurrent.TimeUnit;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;

public final class ApiAssertions {

    private ApiAssertions() {
    }

    public static void assertStatusCode(Response response, int expectedStatus) {
        Assert.assertEquals(response.getStatusCode(), expectedStatus, response.asString());
    }

    public static void assertBodyContains(Response response, String expectedFragment) {
        assertThat(response.asString(), containsString(expectedFragment));
    }

    public static void assertBodyMatches(Response response, Matcher<String> matcher) {
        assertThat(response.asString(), matcher);
    }

    public static void assertHeaderPresent(Response response, String headerName) {
        Assert.assertNotNull(response.getHeader(headerName), "Expected header: " + headerName);
    }

    public static void assertResponseTimeWithinBudget(Response response) {
        long maxMillis = ConfigManager.getInt("api.max.response.time.ms", 5000);
        Assert.assertTrue(
                response.getTimeIn(TimeUnit.MILLISECONDS) <= maxMillis,
                "Response time exceeded budget: " + response.getTimeIn(TimeUnit.MILLISECONDS) + "ms"
        );
    }

    public static void assertErrorMessageNotBlank(Response response) {
        assertThat(response.asString(), is(not(emptyOrNullString())));
    }
}
