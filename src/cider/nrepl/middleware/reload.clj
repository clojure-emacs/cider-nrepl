(ns cider.nrepl.middleware.reload
  "Reload changed namespaces.
  Alternative to cider.nrepl.middleware.refresh, using clj-reload instead
  of tools.namespace."
  (:require
   [cider.nrepl.middleware.util :refer [respond-to]]
   [cider.nrepl.middleware.util.reload :as reload-utils]
   [clojure.string :as str])
  (:import
   (java.lang.management ManagementFactory)))

;; Required here and not in the ns form, to tell whether it's this namespace
;; that loads clj-reload, or the project did already.
(def ^:private project-loaded-clj-reload?
  (contains? (loaded-libs) 'clj-reload.core))

(require '[clj-reload.core :as reload])

(defn- look-back-to
  "Has clj-reload take the files modified since `millis` for changed, when
  it's been looking since some time after that."
  [millis]
  (swap! @#'reload/*state
         (fn [{:keys [since] :as state}]
           (cond-> state
             since (assoc :since (min since millis))))))

;; clj-reload notes what changed from when it's loaded, which is with the first
;; reload asked for, as this namespace is loaded on demand. What was edited
;; between the JVM starting and then would never get reloaded, so it's told to
;; look back to the start. A project that loaded clj-reload has it looking
;; from then already.
;; The price is that the first reload also reloads what was edited and then
;; evaluated by hand, which is current. And should a project's own clj-reload
;; keep its state some other way, it goes without the look back.
(when-not project-loaded-clj-reload?
  (try
    (look-back-to (.getStartTime (ManagementFactory/getRuntimeMXBean)))
    (catch Throwable _)))

(defn operation
  [msg]
  (let [opts {:log-fn (fn [& args]
                        (respond-to msg {:progress (str/join " " args)}))
              :throw false}] ;; mimic the tools.namespace behavior so that we can use `reload-utils/after-reply` uniformly
    (cond
      (::unload msg)                  (reload/unload (assoc opts :only :loaded))
      (reload-utils/flag? msg :all)   (reload/reload (assoc opts :only :all))
      ;; All that's loaded counts as changed.
      (reload-utils/flag? msg :clear) (reload/reload (assoc opts :only :loaded))
      :else                           (reload/reload opts))))

(defn- reload-reply
  [{:keys [session id] :as msg}]
  (let [{:keys [exec]} (meta session)]
    (exec id
          (fn []
            (try
              (reload-utils/before-reply msg)
              (let [{:keys [exception failed] :as result} (operation msg)]
                ;; What it unloaded and loaded before failing counts as well.
                (respond-to msg (select-keys result [:unloaded :loaded]))
                (reload-utils/after-reply exception msg)
                (if exception
                  (reload-utils/error-reply {:error exception :error-ns failed} msg)
                  (respond-to msg {:status :ok})))
              (catch Throwable error
                (reload-utils/error-reply {:error error} msg))))

          (fn [] (respond-to msg {:status :done})))))

(defn- refresh-reply
  "Has the refresh middleware do the reload, with tools.namespace. It's
  looked up when asked for, so that tools.namespace is only loaded for those
  who reload with it."
  [handler msg]
  ((requiring-resolve 'cider.nrepl.middleware.refresh/handle-refresh)
   handler
   (assoc msg :op (if (reload-utils/flag? msg :all) "cider/refresh-all" "cider/refresh"))))

(defn handle-reload [handler msg]
  (case (:op msg)
    "cider/reload" (case (:tool msg "clj-reload")
                     "clj-reload" (reload-reply msg)
                     "tools.namespace" (refresh-reply handler msg)
                     (respond-to msg {:status #{:error :unknown-tool :done}}))
    "cider.clj-reload/reload" (reload-reply msg)
    "cider.clj-reload/reload-all" (reload-reply (assoc msg :all "true"))
    "cider.clj-reload/reload-clear" (reload-reply (assoc msg ::unload true))
    (handler msg)))
