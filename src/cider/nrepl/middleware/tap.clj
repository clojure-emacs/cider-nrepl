(ns cider.nrepl.middleware.tap
  "Stream values sent to `tap>' to the client, and let it inspect them.

  While anyone is subscribed, an `add-tap' handler retains each tapped value
  (bounded, for later inspection) and forwards a short summary to every
  subscriber on its subscribing request - mirroring how the trace middleware
  streams events.  `cider/tap-inspect' starts a normal inspector session on a retained
  value by its index, so the client reuses the existing inspector UI."
  (:require
   [cider.nrepl.middleware.inspect :as inspect]
   [cider.nrepl.middleware.tap.cljs :as tap-cljs]
   [cider.nrepl.middleware.util :refer [end-stream stream stream-send]]
   [cider.nrepl.middleware.util.cljs :as cljs]
   [cider.nrepl.middleware.util.error-handling :refer [with-safe-transport]])
  (:import
   [java.util UUID]))

(def ^:private max-retained-values
  "How many recently tapped values to keep available for `cider/tap-inspect'."
  100)

(def ^:private retained
  "Recently tapped values available for inspection.
  `:vals' maps an integer index to a value; `:order' is the FIFO of indices used
  to evict the oldest once `max-retained-values' is exceeded."
  (atom {:next 0, :vals {}, :order clojure.lang.PersistentQueue/EMPTY}))

(defn- retain!
  "Store VALUE for later inspection and return the index assigned to it."
  [value]
  (-> (swap! retained
             (fn [{:keys [next vals order]}]
               (let [vals  (assoc vals next value)
                     order (conj order next)
                     over? (> (count vals) max-retained-values)]
                 {:next  (inc next)
                  :vals  (if over? (dissoc vals (peek order)) vals)
                  :order (if over? (pop order) order)})))
      :next
      dec))

(defn- release!
  "Let go of the retained values.  The indices carry on from where they were,
  so that an index a client still holds can't come to name another value."
  []
  (swap! retained assoc :vals {} :order clojure.lang.PersistentQueue/EMPTY))

(defn- summarize
  "Return a short, bencode-friendly description of a tapped VALUE."
  [value]
  (let [type (if (nil? value) "nil" (.getName (class value)))
        max  200]
    ;; Printing runs code of the value's own, a lazy seq's for one, and that
    ;; can throw.  Such a value is summarized by its type alone.
    (cond-> {:summary (try
                        (let [s (binding [*print-length* 8, *print-level* 4]
                                  (pr-str value))]
                          (if (> (count s) max)
                            (str (subs s 0 max) " …")
                            s))
                        (catch Exception _
                          (str "#<" type ">")))
             :type    type}
      (counted? value) (assoc :count (count value)))))

(def ^:private subscriptions
  "Map of subscription id -> the stream of the request that subscribed, which
  stays open while the subscription lasts."
  (atom {}))

(declare tap-handler)

(defn- unsubscribe!
  "Drop the tap subscription with the given id, if it still exists, and end the
  request that subscribed.  The last one to go takes the tap handler and the
  retained values with it."
  [id]
  (when-let [stream (locking subscriptions
                      (when-let [stream (get @subscriptions id)]
                        (when (empty? (swap! subscriptions dissoc id))
                          (remove-tap tap-handler)
                          (release!))
                        stream))]
    (end-stream stream)))

(defn- tap-handler
  "Retain a tapped VALUE, once, and send its summary to every subscriber."
  [value]
  ;; Under the lock, so that a value isn't retained after the last subscription
  ;; went and released the others.
  (when-let [[subscribers idx] (locking subscriptions
                                 (when-let [subscribers (seq @subscriptions)]
                                   [subscribers (retain! value)]))]
    (let [summary (assoc (summarize value) :idx idx)]
      (doseq [[id stream] subscribers]
        (try
          (stream-send stream
                       :cider/tap-value summary
                       :status :cider/tap-value)
          (catch Exception _
            ;; The client vanished without unsubscribing (its transport is
            ;; closed), so sending to it would fail on every future `tap>`.
            ;; Drop the dead subscription.
            (unsubscribe! id)))))))

(defn tap-subscribe
  "Stream a summary of every tapped value to the client until
  `cider/tap-unsubscribe'.  The values are retained for `cider/tap-inspect'
  for as long as anyone is subscribed.  The request stays open for the
  summaries, and is `done' when the subscription ends."
  [msg]
  (let [id (str (UUID/randomUUID))
        stream (stream msg)]
    ;; The id goes out first, so that no value gets ahead of it, and without
    ;; `done', which is for `unsubscribe!' to send.
    (stream-send stream :cider/tap-subscribe id)
    (locking subscriptions
      (swap! subscriptions assoc id stream)
      (add-tap tap-handler))
    nil))

(defn tap-unsubscribe
  "Stop streaming tapped values for the given subscription."
  [{:keys [subscription]}]
  (unsubscribe! subscription)
  {:cider/tap-unsubscribe subscription})

(defn tap-inspect
  "Start an inspector session on the retained tapped value at index `idx'."
  [{:keys [idx] :as msg}]
  (let [idx  (some-> idx Long/parseLong)
        vals (:vals @retained)]
    (if (and idx (contains? vals idx))
      ;; Reuse the inspector: this sets the session inspector and returns the
      ;; standard inspector response, so all later inspect ops keep working.
      (inspect/inspect-reply* msg (get vals idx))
      {:status #{:tap-value-not-retained}})))

(defn handle-tap [handler msg]
  ;; In a ClojureScript REPL the JVM `add-tap' can't see taps in the JS runtime,
  ;; so subscribe/unsubscribe are handled by polling the runtime (it streams and
  ;; replies on its own).  `tap-inspect' stays on the Clojure path - cljs taps
  ;; carry no `idx' and aren't inspectable yet.
  (if (and (cljs/grab-cljs-env msg)
           (#{"cider/tap-subscribe" "cider/tap-unsubscribe"} (:op msg)))
    (tap-cljs/handle handler msg)
    (with-safe-transport handler msg
      {"cider/tap-subscribe"   [tap-subscribe :tap-subscribe-error]
       "cider/tap-unsubscribe" [tap-unsubscribe :tap-unsubscribe-error]
       "cider/tap-inspect"     [tap-inspect :tap-inspect-error]})))
