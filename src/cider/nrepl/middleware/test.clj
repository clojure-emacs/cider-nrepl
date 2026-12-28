(ns cider.nrepl.middleware.test
  "Test execution, reporting, and inspection"
  {:author "Jeff Valk"}
  (:require
   [cider.nrepl.middleware.test.cljs :as test-cljs]
   [cider.nrepl.middleware.test.extensions]
   [cider.nrepl.middleware.util :as util :refer [respond-to]]
   [cider.nrepl.middleware.util.cljs :as cljs]
   [cider.nrepl.middleware.util.coerce :as util.coerce]
   [cider.nrepl.middleware.util.error-handling :as err]
   [cider.nrepl.middleware.util.nrepl :as util.nrepl]
   [clojure.walk :as walk]
   [nrepl.middleware.interruptible-eval :as ie]
   [orchard.misc :as misc]
   [orchard.query :as query]
   [orchard.stacktrace :as stacktrace]
   [orchard.test]))

;;; ## Overview
;;
;; This middleware provides test execution and reporting support for the
;; `clojure.test` machinery, on top of `orchard.test`, which does the running
;; and collects the results. Results are indexed by namespace, var, and
;; assertion index within the var. This enables individual test
;; failures/errors to be inspected on demand, including cause and stacktrace
;; detail for errors.
;;
;; Non-passing tests may be re-run for any namespace using the `retest` op.
;; After a fixture threw, that's all the tests of its namespace.
;; Whenever a var's tests are run, their previous results are overwritten, so
;; the session always holds the most recent test result for each var.
;;
;; When a request sets `stream` to "true", progress is sent while the tests
;; run, as `test-event` messages on the request's id, ahead of the final
;; report.

(def ^:dynamic *test-error-handler*
  "A function you can override via `binding`, or safely via `alter-var-root`.
  On test `:error`s, the related Throwable be invoked as the sole argument
  passed to this var.
  For example, you can use this to add an additional `println`,
  for pretty-printing Spec failures. Remember to `flush` if doing so."
  identity)

;;; ## Deprecated
;;
;; The runner moved to `orchard.test`. These keep code that used it from here
;; working, including `defmethod`s on `report`, which is the same multimethod.

(def ^{:deprecated "0.63.0"} report orchard.test/report)
(def ^{:deprecated "0.63.0"} stack-frame orchard.test/stack-frame)
(def ^{:deprecated "0.63.0"} test-result orchard.test/test-result)
(def ^{:deprecated "0.63.0"} test-var orchard.test/test-var)
(def ^{:deprecated "0.63.0"} report-fixture-error orchard.test/report-fixture-error)

(defn ^{:deprecated "0.63.0"} test-var-query
  "Use `orchard.test/run-var-query` instead."
  ([var-query]
   (orchard.test/run-var-query var-query))
  ([var-query fail-fast?]
   (orchard.test/run-var-query var-query {:fail-fast? fail-fast?})))

(defn ^{:deprecated "0.63.0"} test-nss
  "Use `orchard.test/run-namespaces` instead."
  ([m]
   (orchard.test/run-namespaces m))
  ([m fail-fast?]
   (orchard.test/run-namespaces m {:fail-fast? fail-fast?})))

(defn- stringify-messages
  "`clojure.test` allows any object as an assertion message; send them as strings."
  [report]
  (walk/postwalk (fn [x]
                   (if (and (map? x) (contains? x :message))
                     (update x :message str)
                     x))
                 report))

(defn- non-passing [results]
  (filterv (comp #{:fail :error} :type) results))

(defn- trim-passing
  "Leave only the `:type`, `:index` and `:elapsed-time` of the passing
  assertions of `report`. There can be many thousands of those in a big run,
  and clients have no use for the rest, which makes them slow to parse it."
  [report]
  (let [trim #(if (= :pass (:type %))
                (select-keys % [:type :index :elapsed-time])
                %)]
    (update report :results (fn [results]
                              (misc/update-vals
                               #(misc/update-vals (partial mapv trim) %)
                               results)))))

(defn- event-responder
  "Return an `orchard.test` `:on-event` function that streams the events to
  `msg`'s client. Passing assertions are left out: the counts are in the
  summary and the final report has an entry for every assertion."
  [msg]
  (fn [event]
    (respond-to msg {:test-event
                     (util/transform-value
                      (stringify-messages
                       (cond-> event
                         (:results event) (update :results non-passing))))})))

(defn- run-opts [{:keys [fail-fast stream] :as msg}]
  (cond-> {:fail-fast? (= "true" fail-fast)}
    (= "true" stream) (assoc :on-event (event-responder msg))))

(defn- run-tests
  "Run the tests with `run-fn`, given the options for `msg`, and return the
  report ready to be sent, after what the tests printed."
  [msg run-fn]
  (binding [orchard.test/*test-error-handler* *test-error-handler*]
    (try
      (-> (run-fn (run-opts msg)) trim-passing stringify-messages)
      ;; What doesn't end in a newline would wait here.
      (finally
        (flush)
        (.flush ^java.io.Writer *err*)))))

;;; ## Middleware

(def results
  "An atom holding results of test runs, indexed by namespace. This is used to
  reference exception objects from erring tests, and to rerun tests (by
  namespace) that did not pass previously. The var itself will be bound from
  the nREPL session."
  (atom {}))

(def ^:private last-run
  "What the last run was asked to run, which a rerun after a fixture threw
  stays within: the `:var-query` of a test op as the client sent it, or the
  `:tests` of a rerun, a map of namespace to the names of its tests."
  (atom nil))

(def ^:private nrepl-1-3+?
  (util.nrepl/satisfies-version? 1 3))

(defn- session-bindings
  "The bindings to run `msg` with. Since nREPL 1.3, the session's thread has
  the session's own already, with fresh output streams for `msg`, which the
  session's, its previous message's, would replace."
  [session msg]
  (if nrepl-1-3+?
    {#'ie/*msg* msg}
    (assoc @session #'ie/*msg* msg)))

(defn- respond-error
  "Answer `msg` with `e`, which got out of the op's handler: namespace-not-found
  for a namespace that isn't loaded, or the error, with its stack trace."
  [msg e]
  (if (= :namespace-not-found (::util.coerce/id (ex-data e)))
    (respond-to msg :status :namespace-not-found)
    (respond-to msg (err/base-error-response msg e (keyword (str (:op msg) "-error"))))))

(defn- run-in-session
  "Run `f` for `msg` on its session's thread, the way nREPL runs an evaluation,
  and answer `done` once it's over. Nothing may get out of `f`: nREPL's session
  loop then sends no `done`, and its thread dies."
  [{:keys [session id] :as msg} f]
  (let [{:keys [exec]} (meta session)]
    (exec id
          (fn []
            (with-bindings (session-bindings session msg)
              (try (f)
                   (catch Throwable e
                     ;; Nor from answering, with the connection gone.
                     (try (respond-error msg e)
                          (catch Throwable _))))))
          (fn []
            (respond-to msg :status :done)))))

(defn handle-test-var-query-op
  [{:keys [var-query] :as msg}]
  (run-in-session
   msg
   (fn []
     (let [var-query (-> var-query
                         (assoc-in [:ns-query :has-tests?] true)
                         (assoc :test? true)
                         (util.coerce/var-query))
           report (run-tests msg #(orchard.test/run-var-query var-query %))]
       (reset! last-run {:var-query (:var-query msg)})
       (reset! results (:results report))
       (respond-to msg (util/transform-value report))))))

(defn- requested-var-query
  "The var query `msg` asks to run: its `var-query`, or else the one its other
  params stand for. Those are the tests of the namespace `ns`, the ones named
  in `tests` when there are some, and without `ns` the tests of the project."
  [{:keys [var-query ns tests include exclude load?]}]
  (or var-query
      (merge {:include-meta-key include
              :exclude-meta-key exclude}
             (if ns
               (cond-> {:ns-query {:exactly [ns]}}
                 (seq tests) (assoc :exactly (map #(str ns "/" %) tests)))
               {:ns-query {:project? true
                           :load-project-ns? load?}}))))

(defn handle-test-op
  [msg]
  (handle-test-var-query-op (assoc msg :var-query (requested-var-query msg))))

(defn handle-test-all-op
  [msg]
  (handle-test-op (dissoc msg :var-query :ns)))

(defn- test-names
  "The names of the tests `var-query` finds, a query as the client sends it."
  [var-query]
  (->> (assoc var-query :test? true)
       (util.coerce/var-query)
       (query/vars)
       (map (comp :name meta))))

(defn- in-namespace
  "Narrow `var-query`, a query as the client sends it, down to namespace `ns`."
  [var-query ns]
  (cond-> (assoc var-query :ns-query {:exactly [(str ns)]})
    (:exactly var-query)
    (update :exactly (partial filter #(= (str ns) (namespace (symbol %)))))))

(defn- tests-to-rerun
  "The names of the tests of namespace `ns` to run again after something
  outside any one test, like a fixture, kept them from running: the ones the
  last run was to run there, minus those the `include` and `exclude`
  selectors of `msg` leave out."
  [ns {:keys [include exclude]}]
  (let [{:keys [var-query tests]} @last-run
        selected (test-names {:ns-query {:exactly [(str ns)]}
                              :include-meta-key include
                              :exclude-meta-key exclude})]
    (cond
      var-query (filter (set (test-names (in-namespace var-query ns))) selected)
      tests (filter (set (get tests ns)) selected)
      :else selected)))

(defn handle-retest-op
  [msg]
  (run-in-session
   msg
   (fn []
     (let [nss (reduce (fn [ret [ns tests]]
                         (let [problems (filter (comp #{:fail :error} :type)
                                                (mapcat val tests))]
                           (cond
                             (empty? problems) ret
                             ;; A fixture that threw kept the tests from
                             ;; running, so there are no results to tell
                             ;; which ones those were.
                             (some :outside-test problems) (assoc ret ns (tests-to-rerun ns msg))
                             :else (assoc ret ns (distinct (map :var problems))))))
                       {} @results)
           report (run-tests msg #(orchard.test/run-namespaces nss %))]
       (reset! last-run {:tests nss})
       (reset! results (:results report))
       (respond-to msg (util/transform-value report))))))

(defn handle-stacktrace-op
  [{:keys [ns var index session] :as msg}]
  (run-in-session
   msg
   (fn []
     (let [[ns var] (map misc/as-sym [ns var])]
       (if-let [e (get-in @results [ns var index :error])]
         (do (err/remember-analyzed-exception! session e)
             (doseq [cause (stacktrace/analyze e)]
               (respond-to msg cause)))
         (respond-to msg :status :no-error))))))

(defn handle-test [handler msg & _configuration]
  (if (and (cljs/grab-cljs-env msg)
           (test-cljs/handle-test-cljs handler msg))
    ;; Handled by the ClojureScript path.
    nil
    (case (:op msg)
      ("cider/test" "test")         (handle-test-op msg)
      ;; (NOTE: the next two are deprecated, `cider/test` does what they do)
      ("cider/test-all" "test-all") (handle-test-all-op msg)
      ("cider/test-var-query" "test-var-query")   (handle-test-var-query-op msg)
      ("cider/test-stacktrace" "test-stacktrace") (handle-stacktrace-op msg)
      ("cider/retest" "retest")                   (handle-retest-op msg)
      (handler msg))))
