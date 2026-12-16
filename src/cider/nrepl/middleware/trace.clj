(ns cider.nrepl.middleware.trace
  (:require
   [cider.nrepl.middleware.util :refer [end-stream msg->var stream stream-send]]
   [cider.nrepl.middleware.util.error-handling :refer [with-op-aliases with-safe-transport]]
   [orchard.trace :as trace])
  (:import
   [java.util UUID]))

(defn toggle-trace-var
  [msg]
  (if-let [v (msg->var msg)]
    (if (trace/traceable? v)
      (if (trace/traced? v)
        (do (trace/untrace-var* v)
            {:var-name (str v) :var-status "untraced"})
        (do (trace/trace-var* v)
            {:var-name (str v) :var-status "traced"}))
      {:var-name (str v) :var-status "not-traceable"})
    {:status #{:toggle-trace-error :done} :var-status "not-found"}))

(defn toggle-trace-ns
  [{:keys [ns]}]
  (if-let [ns (find-ns (symbol ns))]
    (if (contains? @@#'trace/traced-nses ns)
      (do (trace/untrace-ns* ns)
          {:ns-status "untraced"})
      (do (trace/trace-ns* ns)
          ;; orchard doesn't trace some namespaces, clojure.core for one.
          {:ns-status (if (contains? @@#'trace/traced-nses ns)
                        "traced"
                        "not-traceable")}))
    {:ns-status "not-found"}))

(defn list-traced
  "Return the currently traced vars and namespaces, as strings."
  [_msg]
  {:traced-vars (mapv str @@#'trace/traced-vars)
   :traced-nses (mapv str @@#'trace/traced-nses)})

(defn untrace-all
  "Untrace every currently traced var and namespace.
  Returns the number of vars that were untraced."
  [_msg]
  (let [untraced-count (count @@#'trace/traced-vars)]
    (trace/untrace-all)
    {:untraced-count untraced-count}))

(def ^:private subscriptions
  "Map of subscription id -> its orchard trace `:listener` and the `:stream` of
  the request that subscribed, which stays open while the subscription lasts."
  (atom {}))

(defn- serialize-event
  "Make a trace EVENT bencode-friendly for transport."
  [event]
  (update event :phase name))

(defn- unsubscribe!
  "Drop the trace subscription with the given id, if it still exists, and end
  the request that subscribed. Restores REPL trace output once the last
  subscription is gone."
  [id]
  (when-let [stream (locking subscriptions
                      (let [{:keys [listener stream]} (get @subscriptions id)]
                        (when listener
                          (trace/remove-trace-listener listener))
                        (when (empty? (swap! subscriptions dissoc id))
                          (trace/set-output-mode! :repl))
                        stream))]
    (end-stream stream)))

(defn trace-subscribe
  "Stream trace events to the client until `cider/trace-unsubscribe`.
  Registers an orchard trace listener that forwards each event on this
  request, and routes trace output to listeners instead of the REPL. The
  request stays open for the events, and is `done` when the subscription ends."
  [msg]
  (let [id (str (UUID/randomUUID))
        stream (stream msg)
        listener (fn [event]
                   (try
                     (stream-send stream
                                  :cider/trace-event (serialize-event event)
                                  :status :cider/trace-event)
                     (catch Exception _
                       ;; The listener runs inside the traced call, so a write
                       ;; failure (e.g. the client vanished without
                       ;; unsubscribing, leaving a closed transport) would
                       ;; otherwise propagate into - and break - the user's
                       ;; own evaluation. Drop the dead subscription instead.
                       (unsubscribe! id))))]
    ;; The id goes out first, so that no event gets ahead of it, and without
    ;; `done`, which is for `unsubscribe!` to send.
    (stream-send stream :cider/trace-subscribe id)
    (locking subscriptions
      (swap! subscriptions assoc id {:listener listener :stream stream})
      (trace/add-trace-listener listener)
      (trace/set-output-mode! :listeners))
    nil))

(defn trace-unsubscribe
  "Stop streaming trace events for the given subscription.
  Restores REPL trace output once the last subscription is gone."
  [{:keys [subscription]}]
  (unsubscribe! subscription)
  {:cider/trace-unsubscribe subscription})

(defn handle-trace [handler msg]
  (with-safe-transport handler msg
    (merge
     (with-op-aliases {"cider/toggle-trace-var" [toggle-trace-var :toggle-trace-error]
                       "cider/toggle-trace-ns" [toggle-trace-ns :toggle-trace-error]})
     {"cider/list-traced" [list-traced :list-traced-error]
      "cider/untrace-all" [untrace-all :untrace-all-error]
      "cider/trace-subscribe" [trace-subscribe :trace-subscribe-error]
      "cider/trace-unsubscribe" [trace-unsubscribe :trace-unsubscribe-error]})))
