(ns cider.nrepl.middleware.test-test
  (:require
   [cider.nrepl.middleware.test :as test]
   [cider.nrepl.middleware.util.nrepl :as util.nrepl]
   [cider.nrepl.test-session :as session]
   [cider.test-helpers :refer :all]
   [clojure.string :as str]
   [clojure.test :refer :all]
   [matcher-combinators.clj-test]
   [matcher-combinators.matchers :as matchers]
   [orchard.test]))

;; Ensure tested tests are loaded:
(require 'cider.nrepl.middleware.test-filter-tests)
(require 'cider.nrepl.middleware.test-report-counters-tests)
(require 'cider.nrepl.middleware.test-ns-hook-tests)

(use-fixtures :each session/session-fixture)

(deftest basic-sanity-test
  ;; Just make sure that the namespace loads properly and the macro
  ;; expands without errors. (See #264)
  (is (seq (meta #'test/handle-test))))

;; NB! Most tests in this namespace CANNOT be properly run with cider-test
;; itself because the internal testing results overwrite the outer results! I've
;; spent a lot of time figuring this out, don't repeat my mistake. Just use
;; out-of-process testing (lein test) to validate this namespace.

(deftest only-selected-tests
  (testing "only single test is run with test"
    (are [tests] (let [{:keys [results] :as test-result}
                       (session/message
                        {:op "cider/test"
                         :ns "cider.nrepl.middleware.test-filter-tests"
                         :tests (map name tests)})]
                   (= tests (keys (:cider.nrepl.middleware.test-filter-tests results))))
      [:a-puff-of-smoke-test]
      [:a-smokey-test]
      [:a-puff-of-smoke-test :a-smokey-test]
      [:a-puff-of-smoke-test :a-smokey-test :yet-an-other-test])))

(deftest locations-test
  (testing "the report says where the test vars that ran are defined"
    (is+ {:locations {:cider.nrepl.middleware.test-filter-tests
                      {:a-smokey-test {:file #"cider/nrepl/middleware/test_filter_tests\.clj$"
                                       :line pos-int?}}}}
         (session/message {:op "cider/test"
                           :ns "cider.nrepl.middleware.test-filter-tests"
                           :tests ["a-smokey-test"]}))))

(defn- message-within
  "Like `session/message`, or ::timeout when no `done` comes within 10 seconds."
  [msg]
  (deref (future (session/message msg)) 10000 ::timeout))

(deftest missing-tests-test
  (testing "a test whose namespace isn't loaded"
    (is+ {:status #{"namespace-not-found" "done"}}
         (message-within {:op "cider/test-var-query"
                          :var-query {:exactly ["cider.nrepl.middleware.no-such-tests/a"]}})))

  (testing "tests that aren't there run nothing"
    (is+ {:summary {:test 0}}
         (message-within {:op "cider/test-var-query"
                          :var-query {:exactly ["cider.nrepl.middleware.test-filter-tests/nope"]}}))
    (is+ {:summary {:test 0}}
         (message-within {:op "cider/test"
                          :ns "cider.nrepl.middleware.test-filter-tests"
                          :tests ["nope"]})))

  (testing "no tests, as CIDER asks for a namespace's, run all of them"
    (is+ {:results {:cider.nrepl.middleware.test-filter-tests #(> (count %) 1)}}
         (message-within {:op "cider/test"
                          :ns "cider.nrepl.middleware.test-filter-tests"
                          :tests []}))))

(deftest test-error-test
  (testing "an error answers with it, and done"
    (is+ {:status #{"cider/test-var-query-error" "done"}
          :ex "class java.util.regex.PatternSyntaxException"}
         (message-within {:op "cider/test-var-query"
                          :var-query {:search "["}}))))

(deftest test-output-test
  ;; nREPL binds the output streams for each message since 1.3. Before that, a
  ;; session's are the last evaluation's, and that's where the output goes.
  (when (util.nrepl/satisfies-version? 1 3)
    (testing "what a test prints goes out with the test op's responses"
      ;; Its evaluation leaves its output streams in the session's bindings.
      (session/message {:op "eval"
                        :code "(ns cider.nrepl.middleware.printing-tests
                                 (:require [clojure.test :refer [deftest is]]))
                               (deftest prints
                                 (println \"Printed by the test,\")
                                 (print \"and without a newline\")
                                 (binding [*out* *err*] (print \"to *err* too\"))
                                 (is true))"})
      (try
        (is+ {:out #"Printed by the test,\nand without a newline"
              :err #"to \*err\* too"}
             (message-within {:op "cider/test-var-query"
                              :var-query {:ns-query {:exactly ["cider.nrepl.middleware.printing-tests"]}}}))
        (finally
          (remove-ns 'cider.nrepl.middleware.printing-tests))))))

(deftest test-stacktrace-test
  (session/message {:op "eval"
                    :code "(ns cider.nrepl.middleware.erroring-tests
                             (:require [clojure.test :refer [deftest is]]))
                           (deftest errors
                             (is (throw (ex-info \"Thrown by the test\" {:thrown-by :test}
                                                 (IllegalStateException. \"Its cause\")))))"})
  (try
    (session/message {:op "cider/test-var-query"
                      :var-query {:ns-query {:exactly ["cider.nrepl.middleware.erroring-tests"]}}})
    ;; An exception of the REPL's, analyzed after the tests ran.
    (session/message {:op "eval" :code "(first 1)"})
    (session/message {:op "cider/analyze-last-stacktrace"})
    ;; There's a reply for each cause, and their strings come back joined.
    (is+ {:class #"^clojure\.lang\.ExceptionInfo"
          :message #"^Thrown by the test"}
         (session/message {:op "cider/test-stacktrace"
                           :ns "cider.nrepl.middleware.erroring-tests"
                           :var "errors"
                           :index 0}))
    (testing "the exception of the test is the one to inspect, not the REPL's"
      (let [inspected #(first (:value (session/message (merge {:op "cider/inspect-last-exception"} %))))]
        (is (str/includes? (inspected {:index 0}) "clojure.lang.ExceptionInfo"))
        (is (str/includes? (inspected {:index 0 :ex-data "true"}) ":thrown-by"))
        (is (str/starts-with? (inspected {:index 1}) "(\"Class: \" (:value \"java.lang.IllegalStateException"))
        (is (nil? (inspected {:index 2})))))
    (testing "a position with no error leaves that exception in place"
      (is+ {:status #{"no-error" "done"}}
           (session/message {:op "cider/test-stacktrace"
                             :ns "cider.nrepl.middleware.erroring-tests"
                             :var "errors"
                             :index 1}))
      (is (seq (:value (session/message {:op "cider/inspect-last-exception" :index 0})))))
    (finally
      (remove-ns 'cider.nrepl.middleware.erroring-tests))))

(deftest test-ns-hook-test
  ;; #680: a namespace whose assertions run only through `test-ns-hook` (with no
  ;; standalone `deftest` vars for the var query to find) must still be
  ;; exercised, instead of being silently skipped as "No assertions were run".
  (testing "the test op honors test-ns-hook for a hook-only namespace"
    (is+ {:summary {:test 1 :pass 1 :fail 0 :error 0}}
         (session/message {:op "test"
                           :ns "cider.nrepl.middleware.test-ns-hook-tests"}))))

(deftest only-smoke-test-run-test-deprecated
  (testing "only test marked as smoke is run when test-all is used"
    (is+ {:cider.nrepl.middleware.test-filter-tests {:a-puff-of-smoke-test some?}}
         (:results (session/message {:op      "cider/test-all"
                                     :include ["smoke"]
                                     :exclude ["integration"]}))))

  (testing "only test marked as smoke is run when test-ns is used"
    (is+ {:cider.nrepl.middleware.test-filter-tests {:a-puff-of-smoke-test some?}}
         (:results (session/message {:op      "test"
                                     :ns      "cider.nrepl.middleware.test-filter-tests"
                                     :include ["smoke"]
                                     :exclude ["integration"]}))))

  (testing "only test not marked as integration is run when test-ns is used"
    (is+ {:cider.nrepl.middleware.test-filter-tests {:a-puff-of-smoke-test some?
                                                     :yet-an-other-test some?}}
         (:results (session/message {:op      "test"
                                     :ns      "cider.nrepl.middleware.test-filter-tests"
                                     :exclude ["integration"]}))))

  (testing "marked test is still run if filter is not used"
    (is+ {:cider.nrepl.middleware.test-filter-tests
          (matchers/all-of {:a-puff-of-smoke-test some?}
                           #(> (count %) 1))}
         (:results (session/message {:op "cider/test"
                                     :ns "cider.nrepl.middleware.test-filter-tests"})))))

(deftest one-test-op-test
  (testing "a var query, which the other params don't narrow down"
    (is+ {:cider.nrepl.middleware.test-filter-tests {:a-puff-of-smoke-test some?}}
         (:results (session/message {:op "cider/test"
                                     :ns "cider.nrepl.middleware.no-such-tests"
                                     :var-query {:ns-query {:exactly ["cider.nrepl.middleware.test-filter-tests"]}
                                                 :include-meta-key ["smoke"]
                                                 :exclude-meta-key ["integration"]}}))))

  (testing "neither a var query nor a namespace is the tests of the project"
    (is+ {:cider.nrepl.middleware.test-filter-tests {:a-puff-of-smoke-test some?}}
         (:results (session/message {:op "cider/test"
                                     :load? "true"
                                     :include ["smoke"]
                                     :exclude ["integration"]}))))

  (testing "a rerun after it has nothing to run, as nothing failed"
    (is+ {:summary {:test 0}}
         (session/message {:op "cider/retest"}))))

(deftest only-smoke-test-run-test
  (testing "only test marked as smoke is run when test-var-query is used"
    (is+ {:cider.nrepl.middleware.test-filter-tests {:a-puff-of-smoke-test some?}}
         (:results (session/message {:op "cider/test-var-query"
                                     :var-query {:include-meta-key ["smoke"]
                                                 :exclude-meta-key ["integration"]}}))))

  (testing "only test marked as smoke is run when test-ns is used"
    (is+ {:cider.nrepl.middleware.test-filter-tests {:a-puff-of-smoke-test some?}}
         (:results (session/message {:op "cider/test-var-query"
                                     :var-query {:ns-query {:exactly ["cider.nrepl.middleware.test-filter-tests"]}
                                                 :include-meta-key ["smoke"]
                                                 :exclude-meta-key ["integration"]}}))))

  (testing "only test not marked as integration is run when test-ns is used"
    (is+ {:cider.nrepl.middleware.test-filter-tests {:a-puff-of-smoke-test some?
                                                     :yet-an-other-test some?}}
         (:results (session/message {:op "cider/test-var-query"
                                     :var-query {:ns-query {:exactly ["cider.nrepl.middleware.test-filter-tests"]}
                                                 :exclude-meta-key ["integration"]}}))))

  (testing "marked test is still run if filter is not used"
    (is+ {:cider.nrepl.middleware.test-filter-tests
          (matchers/all-of {:a-puff-of-smoke-test some?}
                           #(> (count %) 1))}
         (:results (session/message {:op "cider/test-var-query"
                                     :var-query {:ns-query {:exactly ["cider.nrepl.middleware.test-filter-tests"]}}})))))

(deftest handling-of-tests-with-throwing-fixtures
  (require 'cider.nrepl.middleware.test-with-throwing-fixtures)
  (testing "If a given deftest's fixture throw an exception, those are gracefully handled"
    (let [orig-fn orchard.test/report-fixture-error]
      (with-redefs [orchard.test/report-fixture-error
                    (fn [ns fixture ^Throwable e]
                      (when-not (= (:data (ex-data e)) 42)
                        ;; Caught wrong exception here, print stacktrace to
                        ;; assist in debugging this.
                        (.printStackTrace e))
                      (orig-fn ns fixture e))]
        (is+ {:status #{"done"}
              :summary {:error 1, :fail 0, :ns 1, :pass 0, :test 0, :var 0}
              :results {:cider.nrepl.middleware.test-with-throwing-fixtures
                        {:orchard.test/unknown
                         [{:error "clojure.lang.ExceptionInfo: I'm an exception inside a fixture! {:data 42}"}]}}}
             (session/message {:op "cider/test"
                               :ns "cider.nrepl.middleware.test-with-throwing-fixtures"}))))))

(deftest retest-after-throwing-fixture-test
  (session/message {:op "eval"
                    :code "(ns cider.nrepl.middleware.fixtures)
                           (def broken? (atom true))
                           (def calls (atom 0))
                           (defn with-system [f]
                             (when @broken? (throw (ex-info \"Thrown by the fixture\" {})))
                             (f))
                           (defn with-connection [f]
                             (when (and @broken? (< 1 (swap! calls inc)))
                               (throw (ex-info \"Thrown by the fixture\" {})))
                             (f))

                           ;; The fixture is another namespace's, and a test goes by its name.
                           (ns cider.nrepl.middleware.once-fixture-tests
                             (:require [cider.nrepl.middleware.fixtures :as fixtures]
                                       [clojure.test :refer [deftest is use-fixtures]]))
                           (use-fixtures :once fixtures/with-system)
                           (deftest passes (is true))
                           (deftest with-system (is true))
                           (deftest ^:integration slow (is true))

                           ;; The fixture lets the first test through.
                           (ns cider.nrepl.middleware.each-fixture-tests
                             (:require [cider.nrepl.middleware.fixtures :as fixtures]
                                       [clojure.test :refer [deftest is use-fixtures]]))
                           (use-fixtures :each fixtures/with-connection)
                           (deftest fails (is false))
                           (deftest fails-as-well (is false))

                           (ns cider.nrepl.middleware.no-fixture-tests
                             (:require [clojure.test :refer [deftest is]]))
                           (deftest passes (is true))
                           (deftest fails (is false))"})
  (try
    (is+ {:summary {:error 2, :fail 2, :pass 1, :test 3}
          :results {:cider.nrepl.middleware.once-fixture-tests {:with-system [{:type "error"}]}
                    :cider.nrepl.middleware.each-fixture-tests {:with-connection [{:type "error"}]}}}
         (session/message {:op "cider/test-var-query"
                           :var-query {:ns-query {:exactly ["cider.nrepl.middleware.once-fixture-tests"
                                                            "cider.nrepl.middleware.each-fixture-tests"
                                                            "cider.nrepl.middleware.no-fixture-tests"]}}}))
    (testing "the errors stay for as long as the fixtures throw"
      (session/message {:op "eval"
                        :code "(reset! cider.nrepl.middleware.fixtures/calls 0)"})
      (is+ {:summary {:error 2, :fail 2, :pass 0}
            :results {:cider.nrepl.middleware.once-fixture-tests {:with-system [{:type "error"}]}
                      :cider.nrepl.middleware.each-fixture-tests {:with-connection [{:type "error"}]}}}
           (session/message {:op "cider/retest"})))
    (testing "the tests the fixtures kept from running are run again"
      (session/message {:op "eval"
                        :code "(reset! cider.nrepl.middleware.fixtures/broken? false)"})
      (let [{:keys [results] :as response} (session/message {:op "cider/retest"
                                                             :exclude ["integration"]})]
        (is+ {:summary {:error 0, :fail 3, :pass 2, :test 5}
              :results {:cider.nrepl.middleware.once-fixture-tests {:passes [{:type "pass"}]
                                                                    :with-system [{:type "pass"}]}
                        :cider.nrepl.middleware.each-fixture-tests {:fails [{:type "fail"}]
                                                                    :fails-as-well [{:type "fail"}]}
                        :cider.nrepl.middleware.no-fixture-tests {:fails [{:type "fail"}]}}}
             response)
        (testing "minus the ones the selectors leave out"
          (is (not (contains? (:cider.nrepl.middleware.once-fixture-tests results) :slow))))
        (testing "while a namespace without such a problem only has its failing tests run"
          (is (not (contains? (:cider.nrepl.middleware.no-fixture-tests results) :passes))))))
    (finally
      (run! remove-ns '[cider.nrepl.middleware.once-fixture-tests
                        cider.nrepl.middleware.each-fixture-tests
                        cider.nrepl.middleware.no-fixture-tests
                        cider.nrepl.middleware.fixtures]))))

(deftest retest-stays-within-the-run-test
  (session/message {:op "eval"
                    :code "(ns cider.nrepl.middleware.scoped-fixture-tests
                             (:require [clojure.test :refer [deftest is use-fixtures]]))
                           (def broken? (atom true))
                           (def failing? (atom false))
                           (use-fixtures :once (fn [f]
                                                 (when @broken? (throw (ex-info \"Thrown by the fixture\" {})))
                                                 (f)))
                           (deftest one (is (not @failing?)))
                           (deftest two (is (not @failing?)))
                           (deftest three (is true))"})
  (let [fix! #(session/message {:op "eval"
                                :code (format "(reset! cider.nrepl.middleware.scoped-fixture-tests/broken? %s)" (not %))})
        ran (fn [response]
              (set (keys (:cider.nrepl.middleware.scoped-fixture-tests (:results response)))))]
    (try
      (testing "after a fixture threw in a run of some of a namespace's tests, only those run again"
        (is+ {:summary {:error 1, :test 0}}
             (session/message {:op "cider/test"
                               :ns "cider.nrepl.middleware.scoped-fixture-tests"
                               :tests ["one" "two"]}))
        (fix! true)
        (is (= #{:one :two} (ran (session/message {:op "cider/retest"})))))
      (testing "and after it threw in a rerun, the tests of that rerun"
        (session/message {:op "eval"
                          :code "(reset! cider.nrepl.middleware.scoped-fixture-tests/failing? true)"})
        (is+ {:summary {:fail 2, :test 3}}
             (session/message {:op "cider/test"
                               :ns "cider.nrepl.middleware.scoped-fixture-tests"}))
        (fix! false)
        (is+ {:summary {:error 1, :test 0}}
             (session/message {:op "cider/retest"}))
        (fix! true)
        (is (= #{:one :two} (ran (session/message {:op "cider/retest"})))))
      (finally
        (remove-ns 'cider.nrepl.middleware.scoped-fixture-tests)))))

(deftest run-test-with-map-as-documentation-message
  (try
    ;; Defined here, as it would fail the suite in a file of its own.
    (eval '(do (ns cider.nrepl.middleware.map-message-test
                 (:require [clojure.test :refer [deftest is]]))
               (deftest failing-with-map-as-message
                 (is false {:key "val"}))))
    (testing "documentation message map is returned as string"
      (is+ {:results
            {:cider.nrepl.middleware.map-message-test
             {:failing-with-map-as-message [{:type "fail"
                                             :message "{:key \"val\"}"}]}}}
           (session/message {:op "cider/test"
                             :ns "cider.nrepl.middleware.map-message-test"})))
    (finally
      (remove-ns 'cider.nrepl.middleware.map-message-test))))

(deftest passing-assertions-are-trimmed-test
  (testing "passing assertions carry nothing a client has no use for"
    (let [results (-> (session/message {:op "cider/test"
                                        :ns "cider.nrepl.middleware.test-filter-tests"
                                        :tests ["a-puff-of-smoke-test"]})
                      (get-in [:results :cider.nrepl.middleware.test-filter-tests
                               :a-puff-of-smoke-test]))]
      (is (= 1 (count results)))
      (is+ {:type "pass" :index 0 :elapsed-time {:ms int?}} (first results))
      (is (= #{:type :index :elapsed-time} (set (keys (first results))))))))

(deftest elapsed-time-test
  (require 'failing-test-ns)
  (require 'failing-test-ns-2)
  (is+ {:results {:failing-test-ns
                  {:fast-failing-test [{:var "fast-failing-test"
                                        ;; Should finish quickly
                                        :elapsed-time {:ms #(< % 200)}}]
                   :slow-failing-test [{:var "slow-failing-test"
                                        ;; Should finish slowly
                                        :elapsed-time {:ms #(> % 950)}}]}}
        :ns-elapsed-time {:failing-test-ns
                          {:humanized #"Completed in \d+ ms"
                           ;; Reports the elapsed time for the entire ns
                           :ms #(> % 950)}}
        :elapsed-time {:humanized #"Completed in \d+ ms"
                       ;; Reports the elapsed time for the entire run,
                       ;; across namespaces
                       :ms #(> % 950)}}
       (session/message {:op "cider/test-var-query"
                         :var-query {:ns-query {:exactly ["failing-test-ns"]}}}))

  (testing "Timing also works for `retest` on all levels"
    (is+ {:elapsed-time {:humanized string?}
          :ns-elapsed-time {:failing-test-ns {:humanized string?}}
          :results {:failing-test-ns
                    {:fast-failing-test [{:elapsed-time {:humanized string?}}]}}}
         (session/message {:op "cider/retest"})))

  (testing "Tests with multiple testing contexts"
    (is+ {:results {:failing-test-ns2
                    {:two-clauses
                     [{:expected some?
                       ;; If a deftest contains two testing
                       ;; contexts, :elapsed-time will be absent
                       :elapsed-time matchers/absent}
                      {:expected some?
                       :elapsed-time matchers/absent}]
                     :uses-are
                     [{:expected some?
                       :elapsed-time matchers/absent}
                      {:expected some?
                       :elapsed-time matchers/absent}]}}
          ;; Timing info is, however, available at the var level.
          :var-elapsed-time {:failing-test-ns2
                             {:two-clauses {:elapsed-time some?}
                              :uses-are {:elapsed-time some?}}}}
         (session/message {:op "cider/test-var-query"
                           :var-query {:ns-query {:exactly ["failing-test-ns2"]}}}))))

(deftest fail-fast-test
  (require 'failing-test-ns)
  (let [test-result (session/message {:op "cider/test-var-query"
                                      :var-query {:ns-query {:exactly ["failing-test-ns"]}}
                                      :fail-fast "true"})]
    (is (= 1
           (count (:failing-test-ns (:results test-result))))))

  (let [test-result (session/message {:op "cider/test-var-query"
                                      :var-query {:ns-query {:exactly ["failing-test-ns"]}}
                                      :fail-fast "false"})]
    (is (= 2
           (count (:failing-test-ns (:results test-result))))))

  (let [test-result (session/message {:op "cider/retest"
                                      :fail-fast "false"})]
    (is (= 2
           (count (:failing-test-ns (:results test-result))))))

  (let [test-result (session/message {:op "cider/retest"
                                      :fail-fast "true"})]
    (is (= 1
           (count (:failing-test-ns (:results test-result)))))))

(deftest report-counters-bound-test
  (testing "*report-counters* is bound during test execution (see #686)"
    (is+ {:summary {:pass 1, :fail 0, :error 0}}
         (session/message {:op "cider/test"
                           :ns "cider.nrepl.middleware.test-report-counters-tests"
                           :tests ["report-counters-bound-test"]}))))

(deftest deprecated-ops-test
  (testing "Deprecated 'test' op still works"
    (is+ {:cider.nrepl.middleware.test-filter-tests {:a-puff-of-smoke-test some?}}
         (:results (session/message {:op      "test"
                                     :ns      "cider.nrepl.middleware.test-filter-tests"
                                     :include ["smoke"]
                                     :exclude ["integration"]}))))

  (testing "Deprecated 'test-all' op still works"
    (is+ {:cider.nrepl.middleware.test-filter-tests {:a-puff-of-smoke-test some?}}
         (:results (session/message {:op      "test-all"
                                     :include ["smoke"]
                                     :exclude ["integration"]}))))

  (testing "Deprecated 'test-var-query' op still works"
    (is+ {:cider.nrepl.middleware.test-filter-tests {:a-puff-of-smoke-test some?}}
         (:results (session/message {:op "test-var-query"
                                     :var-query {:include-meta-key ["smoke"]
                                                 :exclude-meta-key ["integration"]}}))))

  (testing "Deprecated 'retest' op still works"
    (require 'failing-test-ns)
    (session/message {:op "cider/test-var-query"
                      :var-query {:ns-query {:exactly ["failing-test-ns"]}}})
    (is+ {:results {:failing-test-ns some?}}
         (session/message {:op "retest"}))))

;; This spec exercises the deprecated vars on purpose.
#_{:clj-kondo/ignore [:deprecated-var]}
(deftest deprecated-runner-vars-test
  (testing "code extending the old `report` multimethod extends the one in use"
    (is (identical? orchard.test/report test/report)))
  (testing "the old entry points still run tests"
    (require 'failing-test-ns)
    (is+ {:summary {:fail 1}}
         (test/test-nss {'failing-test-ns ['fast-failing-test]}))))

(deftest test-error-handler-test
  (testing "errors are passed to `*test-error-handler*`"
    (require 'cider.nrepl.middleware.test-with-throwing-fixtures)
    (let [proof (atom [])
          orig test/*test-error-handler*]
      (alter-var-root #'test/*test-error-handler* (constantly #(swap! proof conj %)))
      (try
        (session/message {:op "cider/test"
                          :ns "cider.nrepl.middleware.test-with-throwing-fixtures"})
        (finally
          (alter-var-root #'test/*test-error-handler* (constantly orig))))
      (is (= [42] (map (comp :data ex-data) @proof))))))

(deftest stream-test
  (require 'failing-test-ns)
  (let [request {:op "cider/test-var-query"
                 :var-query {:ns-query {:exactly ["failing-test-ns"]}}
                 :fail-fast "false"}
        events (fn [responses] (keep :test-event responses))]
    (testing "progress is streamed ahead of the report when asked for"
      (let [responses (session/message (assoc request :stream "true") false)
            evts (events responses)]
        (is+ [{:type "begin-ns" :ns "failing-test-ns"}
              {:type "end-var" :ns "failing-test-ns"
               :summary {:fail pos?}
               :results [{:type "fail" :expected string?}]}
              {:type "end-var" :results [{:type "fail"}]}
              {:type "end-ns" :ns "failing-test-ns" :elapsed-time {:ms int?}}]
             evts)
        (testing "before the final report"
          (is (< (.indexOf ^java.util.List responses (last (filter :test-event responses)))
                 (.indexOf ^java.util.List responses (first (filter :results responses))))))))
    (testing "nothing is streamed otherwise"
      (is (empty? (events (session/message request false)))))))
