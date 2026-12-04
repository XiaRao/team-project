package frameworks_drivers;
import com.google.gson.JsonParser;
import entity.Country;
import frameworks_drivers.api.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import use_case.common.ApiFailure;
import javax.net.ssl.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.Flow;
import static org.junit.jupiter.api.Assertions.*;
class ApiAdaptersTest {
    final StubHttpClient client = new StubHttpClient();
    final JsonHttpClient http = new JsonHttpClient(client);
    NagerDateHolidayAdapter holidays() { return new NagerDateHolidayAdapter(http, URI.create("https://nagerholidays.com/api/v4/")); }
    GeminiCommentAdapter ai(String key, String model) { return new GeminiCommentAdapter(http,URI.create("https://generativelanguage.googleapis.com/v1beta/models/"),key,model); }
    @Test void holidayAdapterUsesV4AndOnlyNationalPublicHolidays() throws Exception {
        client.body = "[" + holiday("2026-01-01",true,"Public") + "," + holiday("2026-01-02",false,"Public") + "," + holiday("2026-01-03",true,"Bank") + "," + holiday("2026-01-01",true,"Public") + "]";
        assertEquals(Set.of(LocalDate.of(2026,1,1)), holidays().fetchCountryHolidays(Country.CA,2026));
        assertEquals("/api/v4/Holidays/CA/2026",client.request.uri().getPath()); assertEquals("GET",client.request.method());
        assertTrue(client.request.timeout().isPresent());
    }
    @Test void successfulEmptyHolidayResponseIsValidData() throws Exception {
        client.body="[]"; assertTrue(holidays().fetchCountryHolidays(Country.CA,2026).isEmpty());
    }
    @ParameterizedTest @ValueSource(strings={"not json","{}","null","[{\"date\":\"invalid\"}]","[{\"date\":\"2027-01-01\",\"countryCode\":\"CA\"}]","[{\"date\":\"2026-01-01\",\"countryCode\":\"US\"}]"})
    void malformedOrMismatchedHolidayResponsesAreFailures(String body) {
        client.body=body; assertThrows(ApiFailure.class, () -> holidays().fetchCountryHolidays(Country.CA,2026));
    }
    @Test void nonSuccessStatusAndTransportFailuresAreNotEmptyHolidayYears() {
        client.status=503; assertThrows(ApiFailure.class, () -> holidays().fetchCountryHolidays(Country.CA,2026));
        client.status=200; client.ioFailure=true; assertThrows(ApiFailure.class, () -> holidays().fetchCountryHolidays(Country.CA,2026));
    }
    @Test void geminiUsesHeaderCredentialsAndJsonEscapingAndJoinsVisibleTextParts() throws Exception {
        client.body="{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"hidden\",\"thought\":true},{\"text\":\"Study \"},{\"text\":\"today\"}]}}]}";
        String prompt="Task \"quoted\"\nnext line";
        assertEquals("Study today",ai("secret-key","test-model").generateComment(prompt));
        assertEquals("/v1beta/models/test-model:generateContent",client.request.uri().getPath());
        assertEquals("secret-key",client.request.headers().firstValue("x-goog-api-key").orElseThrow());
        assertNull(client.request.uri().getQuery()); assertEquals("POST",client.request.method());
        String body=body(client.request);
        assertEquals(prompt,JsonParser.parseString(body).getAsJsonObject().getAsJsonArray("contents").get(0).getAsJsonObject()
                .getAsJsonArray("parts").get(0).getAsJsonObject().get("text").getAsString());
    }
    @Test void missingGeminiConfigurationFailsWithoutSendingARequest() {
        assertThrows(ApiFailure.class, () -> ai(null,"model").generateComment("test"));
        assertThrows(ApiFailure.class, () -> ai("key",null).generateComment("test"));
        assertThrows(ApiFailure.class, () -> ai("key","../unsafe").generateComment("test")); assertEquals(0,client.calls);
    }
    @ParameterizedTest @ValueSource(strings={"not json","{}","{\"candidates\":[]}","{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\" \"}]}}]}","{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}"})
    void malformedBlockedOrEmptyGeminiResponsesAreFailures(String body) {
        client.body=body; assertThrows(ApiFailure.class, () -> ai("key","model").generateComment("prompt"));
    }
    @Test void geminiHttpFailureUsesServiceFailure() {
        client.status=429; assertThrows(ApiFailure.class, () -> ai("key","model").generateComment("prompt"));
    }
    @Test void interruptedRequestsRestoreTheInterruptFlag() {
        client.interrupted=true;
        try { assertThrows(ApiFailure.class, () -> ai("key","model").generateComment("prompt")); assertTrue(Thread.currentThread().isInterrupted()); }
        finally { Thread.interrupted(); }
    }
    static String holiday(String date,boolean national,String type) {
        return "{\"date\":\""+date+"\",\"countryCode\":\"CA\",\"nationalHoliday\":"+national+",\"holidayTypes\":[\""+type+"\"]}";
    }
    static String body(HttpRequest request) {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream(); CompletableFuture<Void> done=new CompletableFuture<>();
        request.bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<ByteBuffer>() {
            public void onSubscribe(Flow.Subscription subscription) { subscription.request(Long.MAX_VALUE); }
            public void onNext(ByteBuffer buffer) { byte[] data=new byte[buffer.remaining()]; buffer.get(data); bytes.write(data,0,data.length); }
            public void onError(Throwable failure) { done.completeExceptionally(failure); }
            public void onComplete() { done.complete(null); }
        });
        done.join(); return new String(bytes.toByteArray(),StandardCharsets.UTF_8);
    }
    static final class StubHttpClient extends HttpClient {
        String body="[]"; int status=200,calls; HttpRequest request; boolean ioFailure,interrupted;
        @Override @SuppressWarnings("unchecked") public <T> HttpResponse<T> send(HttpRequest request,HttpResponse.BodyHandler<T> handler) throws IOException,InterruptedException {
            this.request=request; calls++; if(ioFailure) throw new IOException("offline"); if(interrupted) throw new InterruptedException();
            String result=body; int code=status;
            return new HttpResponse<T>() {
                public int statusCode(){return code;} public HttpRequest request(){return request;}
                public Optional<HttpResponse<T>> previousResponse(){return Optional.empty();}
                public HttpHeaders headers(){return HttpHeaders.of(Map.of(),(a,b)->true);} public T body(){return (T) result;}
                public Optional<SSLSession> sslSession(){return Optional.empty();} public URI uri(){return request.uri();}
                public HttpClient.Version version(){return HttpClient.Version.HTTP_1_1;}
            };
        }
        @Override public Optional<CookieHandler> cookieHandler(){return Optional.empty();}
        @Override public Optional<Duration> connectTimeout(){return Optional.of(Duration.ofSeconds(1));}
        @Override public Redirect followRedirects(){return Redirect.NEVER;}
        @Override public Optional<ProxySelector> proxy(){return Optional.empty();}
        @Override public SSLContext sslContext(){try{return SSLContext.getDefault();}catch(Exception e){throw new IllegalStateException(e);}}
        @Override public SSLParameters sslParameters(){return new SSLParameters();}
        @Override public Optional<Authenticator> authenticator(){return Optional.empty();}
        @Override public Version version(){return Version.HTTP_1_1;}
        @Override public Optional<Executor> executor(){return Optional.empty();}
        @Override public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest r,HttpResponse.BodyHandler<T> h){throw new UnsupportedOperationException();}
        @Override public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest r,HttpResponse.BodyHandler<T> h,HttpResponse.PushPromiseHandler<T> p){throw new UnsupportedOperationException();}
    }
}
