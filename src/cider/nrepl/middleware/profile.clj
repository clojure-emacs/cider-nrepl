(ns cider.nrepl.middleware.profile
  "Simplistic manual tracing profiler for coarse usecases where the accuracy
  doesn't matter much and you already know which functions to measure."
  (:require
   [cider.nrepl.middleware.util :refer [msg->var]]
   [cider.nrepl.middleware.util.error-handling :refer [with-safe-transport]]
   [cider.nrepl.middleware.inspect :as inspect-mw]
   [nrepl.misc :refer [response-for]]
   [orchard.profile :as profile]))

(defn toggle-var-reply [msg]
  (if-let [v (msg->var msg)]
    (if (profile/profiled? v)
      (do (profile/unprofile-var v)
          (response-for msg :status :done :value "unprofiled"))
      (if (profile/profilable? v)
        (do (profile/profile-var v)
            (response-for msg :status :done :value "profiled"))
        (response-for msg :status [:done :profile-invalid-var])))
    (response-for msg :status #{:profile-no-such-var :done})))

(defn toggle-ns-reply [{:keys [ns transport] :as msg}]
  (let [profiled? (profile/toggle-profile-ns (symbol ns))]
    (response-for msg
                  :status :done
                  :value (if profiled? "profiled" "unprofiled"))))

(defn- with-target
  "Call `on-var` with the var the `ns` and `sym` of `msg` name, or `on-ns` with
  the namespace its `ns` names when there's no `sym`, or `on-nothing` when
  there's neither. Replies that the target doesn't exist if it doesn't."
  [{:keys [ns sym] :as msg} on-var on-ns on-nothing]
  (let [the-ns (some-> ns symbol find-ns)]
    (cond
      (and ns sym) (if-let [v (and the-ns (msg->var msg))]
                     (on-var v)
                     (response-for msg :status #{:profile-no-such-var :done}))
      ns           (if the-ns
                     (on-ns the-ns)
                     (response-for msg :status #{:profile-no-such-ns :done}))
      :else        (on-nothing))))

(defn profile-reply
  "Profile the var or the namespace of `msg`, unless it's profiled already."
  [msg]
  (let [profiled (response-for msg :status :done :value "profiled")]
    (with-target msg
      (fn [v]
        (cond
          (profile/profiled? v)   profiled
          (profile/profilable? v) (do (profile/profile-var v) profiled)
          :else (response-for msg :status #{:profile-invalid-var :done})))
      (fn [ns]
        (profile/profile-ns ns)
        ;; orchard leaves a few namespaces alone, `clojure.core` for one.
        (if (contains? (profile/profiled-nses) ns)
          profiled
          (response-for msg :status #{:profile-invalid-ns :done})))
      #(response-for msg :status #{:profile-no-target :done}))))

(defn unprofile-reply
  "Stop profiling the var or the namespace of `msg`, or everything when it names
  neither."
  [msg]
  (let [unprofiled (response-for msg :status :done :value "unprofiled")]
    (with-target msg
      (fn [v] (profile/unprofile-var v) unprofiled)
      (fn [ns] (profile/unprofile-ns ns) unprofiled)
      (fn [] (profile/unprofile-all) unprofiled))))

(defn list-reply
  "Say what's profiled: the vars, and the namespaces profiled as a whole."
  [msg]
  (response-for msg
                :status :done
                :vars (sort (map #(subs (str %) 2) (profile/profiled-vars)))
                :namespaces (sort (map (comp str ns-name) (profile/profiled-nses)))))

(defn summary-reply
  "Return profiling summary optimized for viewing through CIDER inspector."
  [{:keys [transport] :as msg}]
  (let [summary (profile/summary-for-inspector)]
    (inspect-mw/inspect-reply*
     ;; The table view takes its columns from the first row, so an empty
     ;; summary is shown in the normal view.
     (cond-> (assoc msg :max-coll-size 1) ;; To narrow :samples column.
       (seq summary) (assoc :view-mode :table))
     summary)))

(defn clear-reply [msg]
  (profile/clear)
  (response-for msg :status [:done :profile-cleared]))

(defn handle-profile [handler msg]
  (with-safe-transport handler msg
    "cider/profile"            profile-reply
    "cider/unprofile"          unprofile-reply
    "cider/profile-list"       list-reply
    "cider/profile-toggle-var" toggle-var-reply
    "cider/profile-toggle-ns"  toggle-ns-reply
    "cider/profile-summary"    summary-reply
    "cider/profile-clear"      clear-reply))
