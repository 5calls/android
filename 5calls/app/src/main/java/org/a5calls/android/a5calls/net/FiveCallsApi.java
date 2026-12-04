package org.a5calls.android.a5calls.net;

import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.Nullable;

import com.android.volley.AuthFailureError;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.JsonArrayRequest;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.StringRequest;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import org.a5calls.android.a5calls.BuildConfig;
import org.a5calls.android.a5calls.model.AccountManager;
import org.a5calls.android.a5calls.model.Contact;
import org.a5calls.android.a5calls.model.CustomizedContactScript;
import org.a5calls.android.a5calls.model.HourlyCallCount;
import org.a5calls.android.a5calls.model.Issue;
import org.a5calls.android.a5calls.model.Outcome;
import org.a5calls.android.a5calls.model.RepNotice;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.lang.reflect.Type;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Class to handle server gets and posts.
 */
public class FiveCallsApi {
    private static final String TAG = "FiveCallsApi";

    // Set TESTING "true" to set a parameter to the count call request which marks it as a test
    // request on the server. This will only work on debug builds.
    protected static final boolean TESTING = true;

    private static final String REQUEST_URL_ENCODING_CHARSET = "UTF-8";

    private static final String GET_ISSUES_REQUEST = "https://api.5calls.org/v1/issues";
    private static final String GET_ISSUES_REQUEST_PARAM_STATE = "state";

    private static final String GET_CONTACTS_REQUEST = "https://api.5calls.org/v1/reps?location=";

    private static final String GET_REPORT = "https://api.5calls.org/v1/report";

    private static final String NEWSLETTER_SUBSCRIBE = "https://buttondown.com/api/emails/embed-subscribe/5calls";

    private static final String SEARCH_TRACKING = "https://api.5calls.org/v1/users/search";
    
    private static final String GET_CUSTOMIZED_SCRIPTS = "https://api.5calls.org/v1/issue/%s/script";

    private static final String PUSH_REGISTER = "https://api.5calls.org/v1/push/register";

    public interface CallRequestListener {
        void onRequestError();

        void onJsonError();

        void onReportReceived(int count, boolean donateOn, long serverTime,
                              List<HourlyCallCount> hourlyCounts);

        void onCallReported();
    }

    public interface IssuesRequestListener {
        void onRequestError();

        void onJsonError();

        void onIssuesReceived(List<Issue> issues);
    }

    public interface ContactsRequestListener {
        void onRequestError();

        void onJsonError();

        void onAddressError();

        void onContactsReceived(String locationName, String districtId, boolean isDistrictSplit,
                                boolean isLowAccuracy, List<Contact> contacts, boolean stateChanged);
    }

    public interface NewsletterSubscribeCallback {
        void onSuccess();
        void onError();
    }

    public interface ScriptsRequestListener {
        void onRequestError(String issueId);

        void onJsonError(String issueId);

        void onScriptsReceived(String issueId, List<CustomizedContactScript> scripts);
    }

    private RequestQueue mRequestQueue;
    private Gson mGson;
    private List<CallRequestListener> mCallRequestListeners = new ArrayList<>();
    private List<IssuesRequestListener> mIssuesRequestListeners = new ArrayList<>();
    private List<ContactsRequestListener> mContactsRequestListeners = new ArrayList<>();
    private List<ScriptsRequestListener> mScriptsRequestListeners = new ArrayList<>();

    private final String mCallerId;
    private final Context mContext;

    @Nullable private RepNotice mRepNotice;

    public FiveCallsApi(String callerId, RequestQueue requestQueue, Context context) {
        // TODO: Using OkHttpClient and OkHttpStack cause failures on multiple types of Samsung
        // Galaxy devices.
        mCallerId = callerId;
        mContext = context;
        //mRequestQueue = Volley.newRequestQueue(context, new OkHttpStack(new OkHttpClient()));
        mRequestQueue = requestQueue;
        mGson = new GsonBuilder()
                .serializeNulls()
                .registerTypeAdapter(Outcome.Status.class, new OutcomeStatusTypeAdapter())
                .create();
    }

    public void registerCallRequestListener(CallRequestListener callRequestListener) {
        mCallRequestListeners.add(callRequestListener);
    }

    public void unregisterCallRequestListener(CallRequestListener callRequestListener) {
        mCallRequestListeners.remove(callRequestListener);
    }

    public void registerIssuesRequestListener(IssuesRequestListener issuesRequestListener) {
        mIssuesRequestListeners.add(issuesRequestListener);
    }

    public void unregisterIssuesRequestListener(IssuesRequestListener issuesRequestListener) {
        mIssuesRequestListeners.remove(issuesRequestListener);
    }

    public void registerContactsRequestListener(ContactsRequestListener contactsRequestListener) {
        mContactsRequestListeners.add(contactsRequestListener);
    }

    public void unregisterContactsRequestListener(ContactsRequestListener contactsRequestListener) {
        mContactsRequestListeners.remove(contactsRequestListener);
    }

    @Nullable
    public RepNotice getRepNotice() {
        return mRepNotice;
    }

    public void registerScriptsRequestListener(ScriptsRequestListener scriptsRequestListener) {
        mScriptsRequestListeners.add(scriptsRequestListener);
    }

    public void unregisterScriptsRequestListener(ScriptsRequestListener scriptsRequestListener) {
        mScriptsRequestListeners.remove(scriptsRequestListener);
    }

    public void getIssues() {
        Uri.Builder urlBuilder = Uri.parse(GET_ISSUES_REQUEST).buildUpon();

        // Include state parameter if we have it stored
        String state = AccountManager.Instance.getState(mContext);
        if (!TextUtils.isEmpty(state)) {
            urlBuilder.appendQueryParameter(GET_ISSUES_REQUEST_PARAM_STATE, state);
        }

        String url = urlBuilder.build().toString();
        buildIssuesRequest(url, mIssuesRequestListeners);
    }

    public void getContacts(String address) {
        try {
            // URL encode the address parameter for safe transmission
            buildContactsRequest(GET_CONTACTS_REQUEST + URLEncoder.encode(address, REQUEST_URL_ENCODING_CHARSET), mContactsRequestListeners);
        } catch (UnsupportedEncodingException e) {
            // UTF-8 is always supported, this should never happen but fall back anyway
            buildContactsRequest(GET_CONTACTS_REQUEST + address, mContactsRequestListeners);
        }
    }

    public void getCustomizedScripts(String issueId, List<String> contactIds, String location, String name) {
        String url = String.format(GET_CUSTOMIZED_SCRIPTS, issueId);
        Uri.Builder urlBuilder = Uri.parse(url).buildUpon();

        // Add contact IDs as comma-separated parameter
        if (contactIds != null && !contactIds.isEmpty()) {
            StringBuilder contactIdBuilder = new StringBuilder();
            for (int i = 0; i < contactIds.size(); i++) {
                if (i > 0) {
                    contactIdBuilder.append(",");
                }
                contactIdBuilder.append(contactIds.get(i));
            }
            urlBuilder.appendQueryParameter("contact_ids", contactIdBuilder.toString());
        }

        // Add location parameter (appendQueryParameter handles URL encoding automatically)
        if (location != null && !location.isEmpty()) {
            urlBuilder.appendQueryParameter("location", location);
        }

        // Add optional name parameter (appendQueryParameter handles URL encoding automatically)
        if (name != null && !name.isEmpty()) {
            urlBuilder.appendQueryParameter("name", name);
        }

        buildScriptsRequest(issueId, urlBuilder.build().toString(), mScriptsRequestListeners);
    }

    private void buildIssuesRequest(String url, final List<IssuesRequestListener> listeners) {
        // Request a JSON Object response from the provided URL.
        JsonArrayRequest issuesRequest = new JsonArrayRequest(
                Request.Method.GET, url, null, new Response.Listener<JSONArray>() {
            @Override
            public void onResponse(JSONArray response) {
                if (response == null) {
                    for (IssuesRequestListener listener : listeners) {
                        listener.onJsonError();
                    }
                    return;
                }
                Type listType = new TypeToken<ArrayList<Issue>>(){}.getType();
                List<Issue> issues = mGson.fromJson(response.toString(),
                        listType);

                issues = Outcome.filterSkipOutcomes(issues);

                // TODO: Sanitize contact IDs here
                for (IssuesRequestListener listener : listeners) {
                    listener.onIssuesReceived(issues);
                }
            }
        }, new Response.ErrorListener() {
            @Override
            public void onErrorResponse(VolleyError error) {
                for (IssuesRequestListener listener : listeners) {
                    listener.onRequestError();
                }
            }
        });
        issuesRequest.setTag(TAG);
        // Add the request to the RequestQueue.
        mRequestQueue.add(issuesRequest);
    }

    private void buildContactsRequest(String url, final List<ContactsRequestListener> listeners) {
            // Request a JSON Object response from the provided URL.
            JsonObjectRequest contactsRequest = new JsonObjectRequest(
                    Request.Method.GET, url, null, new Response.Listener<JSONObject>() {
                @Override
                public void onResponse(JSONObject response) {
                    if (response != null) {
                        String locationName = "";
                        boolean isDistrictSplit = false;
                        boolean isLowAccuracy = false;
                        try {
                            locationName = response.getString("location");
                            if (response.has("isSplit")) {
                                isDistrictSplit = response.getBoolean("isSplit");
                            }
                            if (response.has("lowAccuracy")) {
                                isLowAccuracy = response.getBoolean("lowAccuracy");
                            }
                        } catch (JSONException e) {
                            for (ContactsRequestListener listener : listeners) {
                                listener.onJsonError();
                            }
                        }
                        JSONArray jsonArray = response.optJSONArray("representatives");
                        if (jsonArray == null) {
                            for (ContactsRequestListener listener : listeners) {
                                listener.onJsonError();
                            }
                            return;
                        }

                        Type listType = new TypeToken<ArrayList<Contact>>(){}.getType();
                        List<Contact> contacts = mGson.fromJson(jsonArray.toString(), listType);
                        mRepNotice = RepNotice.fromRepsResponse(response);

                        String districtId = "";
                        boolean stateChanged = false;
                        try {
                            String state = response.getString("state");
                            String district = response.getString("district");
                            if (!TextUtils.isEmpty(state) && !TextUtils.isEmpty(district)) {
                                // Check if state has changed
                                String currentState = AccountManager.Instance.getState(mContext);
                                stateChanged = !state.equals(currentState);
                                
                                // Store state and district separately
                                AccountManager.Instance.setState(mContext, state);
                                AccountManager.Instance.setDistrict(mContext, district);
                                
                                districtId = state + "-" + district;
                                // the api targets notifications by district, so
                                // it needs to hear about a change
                                PushRegistration.INSTANCE.updateDistrict(mContext);
                            }
                        } catch (JSONException e) {
                            e.printStackTrace();
                        }

                        for (ContactsRequestListener listener : listeners) {
                            listener.onContactsReceived(locationName, districtId, isDistrictSplit,
                                    isLowAccuracy, contacts, stateChanged);
                        }
                    }
                }
            }, new Response.ErrorListener() {
                @Override
                public void onErrorResponse(VolleyError error) {
                    if (error.networkResponse != null && error.networkResponse.statusCode == 400) {
                        // Address error. We reached the server but it couldn't create a response.
                        for (ContactsRequestListener listener : listeners) {
                            listener.onAddressError();
                        }
                        return;
                    }
                    for (ContactsRequestListener listener : listeners) {
                        listener.onRequestError();
                    }
                }
            });
            contactsRequest.setTag(TAG);
            // Add the request to the RequestQueue.
            mRequestQueue.add(contactsRequest);
    }

    private void buildScriptsRequest(final String issueId, String url, final List<ScriptsRequestListener> listeners) {
        JsonObjectRequest scriptsRequest = new JsonObjectRequest(
                Request.Method.GET, url, null, new Response.Listener<JSONObject>() {
            @Override
            public void onResponse(JSONObject response) {
                if (response == null) {
                    for (ScriptsRequestListener listener : listeners) {
                        listener.onJsonError(issueId);
                    }
                    return;
                }

                // Parse the map of contactId -> script string
                List<CustomizedContactScript> scripts = new ArrayList<>();
                Iterator<String> keys = response.keys();
                while (keys.hasNext()) {
                    String contactId = keys.next();
                    try {
                        String scriptText = response.getString(contactId);
                        CustomizedContactScript script = new CustomizedContactScript();
                        script.id = contactId;
                        script.script = scriptText;
                        scripts.add(script);
                    } catch (JSONException e) {
                        // Skip this contact if there's a parsing error
                    }
                }

                // Create a copy to avoid ConcurrentModificationException when listeners unregister themselves
                List<ScriptsRequestListener> listenersCopy = new ArrayList<>(listeners);
                for (ScriptsRequestListener listener : listenersCopy) {
                    listener.onScriptsReceived(issueId, scripts);
                }
            }
        }, new Response.ErrorListener() {
            @Override
            public void onErrorResponse(VolleyError error) {
                // Create a copy to avoid ConcurrentModificationException when listeners unregister themselves
                List<ScriptsRequestListener> listenersCopy = new ArrayList<>(listeners);
                for (ScriptsRequestListener listener : listenersCopy) {
                    listener.onRequestError(issueId);
                }
            }
        });
        scriptsRequest.setTag(TAG);
        mRequestQueue.add(scriptsRequest);
    }

    public void getReport() {
        JsonObjectRequest reportRequest = new JsonObjectRequest(
                Request.Method.GET, GET_REPORT, null, response -> {
                    try {
                        int count = response.getInt("count");
                        boolean donateOn = response.getBoolean("donateOn");
                        long serverTime = 0;
                        if (response.has("serverTime")) {
                            serverTime = response.getLong("serverTime");
                        }
                        JSONArray jsonArray = response.optJSONArray("hourlyCalls");
                        List<HourlyCallCount> hourlyCounts = null;
                        if (jsonArray != null) {
                            Type listType = new TypeToken<ArrayList<HourlyCallCount>>(){}.getType();
                            hourlyCounts = mGson.fromJson(jsonArray.toString(), listType);
                        }
                        for (CallRequestListener listener : mCallRequestListeners) {
                            listener.onReportReceived(count, donateOn, serverTime, hourlyCounts);
                        }
                    } catch (JSONException e) {
                        for (CallRequestListener listener : mCallRequestListeners) {
                            listener.onJsonError();
                        }
                        e.printStackTrace();
                    }
                }, this::onRequestError);
        reportRequest.setTag(TAG); // TODO: same tag OK?
        // Add the request to the RequestQueue.
        mRequestQueue.add(reportRequest);
    }

    public void reportCall(final String issueId, final String contactId,
                           final Outcome.Status result, final String phone) {
        String getReport = GET_REPORT;
        StringRequest request = new StringRequest(Request.Method.POST, getReport,
                response -> {
                    for (CallRequestListener listener : mCallRequestListeners) {
                        listener.onCallReported();
                    }
                }, error -> onRequestError(error)) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<String, String>();
                params.put("issueid", issueId);
                params.put("result", result.toString());
                params.put("contactid", contactId);
                params.put("via", (BuildConfig.DEBUG && TESTING) ? "test" : "android");
                params.put("callerid", mCallerId);
                if (!TextUtils.isEmpty(phone)) {
                    params.put("phone", phone);
                }
                return params;
            }

            @Override
            public Map<String, String> getHeaders() throws AuthFailureError {
                Map<String, String> params = new HashMap<>();
                params.put("Content-Type", "application/x-www-form-urlencoded");
                return params;
            }
        };
        request.setTag(TAG);
        // Add the request to the RequestQueue.
        mRequestQueue.add(request);
    }

    public void newsletterSubscribe(String email, NewsletterSubscribeCallback callback) {
        StringRequest request = new StringRequest(Request.Method.POST, NEWSLETTER_SUBSCRIBE,
                new Response.Listener<String>() {
                    @Override
                    public void onResponse(String response) {
                        callback.onSuccess();
                    }
                }, new Response.ErrorListener() {
            @Override
            public void onErrorResponse(VolleyError error) {
                callback.onError();
            }
        }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<String, String>();
                params.put("email", email);
                params.put("tag", "android");
                return params;
            }

            @Override
            public Map<String, String> getHeaders() throws AuthFailureError {
                Map<String, String> params = new HashMap<>();
                params.put("Content-Type", "application/x-www-form-urlencoded");
                return params;
            }
        };
        request.setTag(TAG);
        // Add the request to the RequestQueue.
        mRequestQueue.add(request);
    }

    public void reportSearch(String searchTerm) {
        try {
            JSONObject jsonBody = new JSONObject();
            jsonBody.put("query", searchTerm);
            jsonBody.put("via", "android");

            JsonObjectRequest request = new JsonObjectRequest(Request.Method.POST, SEARCH_TRACKING,
                    jsonBody, response -> {
                // Search report successful - no action needed
            }, error -> Log.w(TAG, "Search tracking failed: " + error.getMessage())) {
                @Override
                public Map<String, String> getHeaders() throws AuthFailureError {
                    Map<String, String> params = new HashMap<>();
                    if (!TextUtils.isEmpty(mCallerId)) {
                        params.put("X-Caller-ID", mCallerId);
                    }
                    return params;
                }
            };
            request.setTag(TAG);
            // Add the request to the RequestQueue.
            mRequestQueue.add(request);
        } catch (JSONException e) {
            Log.w(TAG, "Failed to create search tracking JSON: " + e.getMessage());
        }
    }

    /**
     * Registers an FCM token with the API. Registration upserts on the token, so
     * this is also how a token or its district stays fresh. An empty district
     * means we don't know it yet.
     */
    public void registerPushToken(String token, String district) {
        try {
            JSONObject jsonBody = new JSONObject();
            jsonBody.put("token", token);
            jsonBody.put("platform", "android");
            jsonBody.put("district", district);
            sendPushRequest(Request.Method.POST, jsonBody);
        } catch (JSONException e) {
            Log.w(TAG, "Failed to create push registration JSON: " + e.getMessage());
        }
    }

    public void unregisterPushToken(String token) {
        try {
            JSONObject jsonBody = new JSONObject();
            jsonBody.put("token", token);
            sendPushRequest(Request.Method.DELETE, jsonBody);
        } catch (JSONException e) {
            Log.w(TAG, "Failed to create push unregistration JSON: " + e.getMessage());
        }
    }

    private void sendPushRequest(int method, JSONObject jsonBody) {
        if (TextUtils.isEmpty(mCallerId)) {
            Log.w(TAG, "No caller id yet, skipping push registration");
            return;
        }

        JsonObjectRequest request = new JsonObjectRequest(method, PUSH_REGISTER, jsonBody,
                response -> Log.d(TAG, "Push registration updated"),
                error -> Log.w(TAG, "Push registration failed: " + error.getMessage())) {
            @Override
            public Map<String, String> getHeaders() throws AuthFailureError {
                Map<String, String> params = new HashMap<>();
                params.put("Content-Type", "application/json");
                params.put("X-Caller-ID", mCallerId);
                return params;
            }
        };
        request.setTag(TAG);
        // Add the request to the RequestQueue.
        mRequestQueue.add(request);
    }

    private void onRequestError(VolleyError error) {
        for (CallRequestListener listener : mCallRequestListeners) {
            listener.onRequestError();
        }
        if (error.getMessage() == null) {
            Log.d("Error", "no message");
        } else {
            Log.d("Error", error.getMessage());
        }
    }
}
