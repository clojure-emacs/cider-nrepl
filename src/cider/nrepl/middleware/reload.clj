(ns cider.nrepl.middleware.reload
  "Reload changed namespaces.
  Alternative to cider.nrepl.middleware.refresh, using clj-reload instead
  of tools.namespace."
  (:require
   [cider.nrepl.middleware.util :refer [respond-to]]
   [cider.nrepl.middleware.util.reload :as reload-utils]
   [clj-reload.core :as reload]
   [clojure.string :as str]))

(defn operation
  [msg]
  (let [opts {:log-fn (fn [& args]
                        (respond-to msg {:progress (str/join " " args)}))
              :throw false}] ;; mimic the tools.namespace behavior so that we can use `reload-utils/after-reply` uniformly
    (cond
      (:all msg)   (reload/reload (assoc opts :only :all))
      (:clear msg) (reload/unload opts)
      :else        (reload/reload opts))))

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

(defn handle-reload [handler msg]
  (case (:op msg)
    "cider.clj-reload/reload" (reload-reply msg)
    "cider.clj-reload/reload-all" (reload-reply (assoc msg :all true))
    "cider.clj-reload/reload-clear" (reload-reply (assoc msg :clear true))
    (handler msg)))
