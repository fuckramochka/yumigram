package org.telegram.messenger.yumigram.update;

import java.io.IOException;
import java.io.EOFException;
import java.io.InterruptedIOException;
import java.util.HashSet;
import java.util.concurrent.TimeUnit;
import okhttp3.HttpUrl;
import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** Public release assets only. Never attach the Actions credential to these requests. */
final class ApkTransport implements YumiDownloadEngine.Transport {
    static final class TransientHttpException extends IOException {
        TransientHttpException(int code) { super("Temporary APK HTTP " + code); }
    }
    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS).build();
    private final HashSet<Call> calls = new HashSet<>();
    private final String url;
    private boolean stopped;

    ApkTransport(String url) { this.url = url; }

    @Override public synchronized void cancel() {
        stopped = true;
        for (Call call : calls) call.cancel();
    }

    @Override public void get(long start, long end, long size, boolean range, YumiDownloadEngine.Sink sink)
            throws IOException {
        String currentUrl = url;
        for (int redirect = 0; redirect <= 5; redirect++) {
            HttpUrl parsed = HttpUrl.parse(currentUrl);
            if (!isTrusted(parsed)) throw new IOException("Untrusted GitHub release URL");
            Request.Builder builder = new Request.Builder().url(parsed)
                    .header("Accept-Encoding", "identity")
                    .header("User-Agent", "Yumigram-Android/" + YumiUpdateManager.CURRENT_VERSION);
            if (range) builder.header("Range", "bytes=" + start + "-" + end);
            Call call = CLIENT.newCall(builder.build());
            synchronized (this) {
                if (stopped) throw new InterruptedIOException();
                calls.add(call);
            }
            try (Response response = call.execute()) {
                int code = response.code();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    if (redirect == 5) throw new IOException("Too many GitHub asset redirects");
                    String location = response.header("Location");
                    HttpUrl next = location == null ? null : response.request().url().resolve(location);
                    if (!isTrusted(next)) throw new IOException("Untrusted GitHub asset redirect");
                    currentUrl = next.toString();
                    continue;
                }
                if (range && (code == 200 || code == 416 || code == 206 &&
                        !("bytes " + start + "-" + end + "/" + size).equals(response.header("Content-Range"))))
                    throw new YumiDownloadEngine.NoRanges();
                if (code == 408 || code == 429 || code >= 500 && code <= 599)
                    throw new TransientHttpException(code);
                if (code != (range ? 206 : 200)) throw new IOException("APK HTTP " + code);
                ResponseBody body = response.body();
                if (body == null) throw new IOException("Missing APK response body");
                long expectedLength = end - start + 1;
                long responseLength = body.contentLength();
                if (responseLength >= 0 && responseLength < expectedLength)
                    throw new EOFException("Short APK response body");
                if (responseLength > expectedLength)
                    throw new IOException("Unexpected APK response size");
                sink.accept(body.byteStream());
                return;
            } finally {
                synchronized (this) { calls.remove(call); }
            }
        }
        throw new IOException("GitHub asset redirect limit exceeded");
    }

    private boolean isTrusted(HttpUrl candidate) {
        // GitHub's asset redirect may carry a signed query string, but neither
        // userinfo nor fragments are meaningful to the download. Rejecting
        // them also prevents OkHttp from deriving Basic Authorization from a
        // URL supplied by release metadata.
        if (candidate == null || !"https".equals(candidate.scheme()) || candidate.port() != 443
                || !candidate.username().isEmpty() || !candidate.password().isEmpty()
                || candidate.fragment() != null) return false;
        String host = candidate.host().toLowerCase(java.util.Locale.ROOT);
        if (host.equals("github.com")) {
            return candidate.encodedPath().matches("/" + java.util.regex.Pattern.quote(YumiUpdateManager.GITHUB_REPO)
                    + "/releases/download/[^/]+/[^/]+\\.apk");
        }
        return host.equals("release-assets.githubusercontent.com")
                || host.equals("objects.githubusercontent.com")
                || host.equals("github-production-release-asset-2e65be.s3.amazonaws.com");
    }
}
