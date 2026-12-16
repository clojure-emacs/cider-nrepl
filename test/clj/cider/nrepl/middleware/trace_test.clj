(ns cider.nrepl.middleware.trace-test
  (:require
   [cider.nrepl.middleware.trace :refer :all]
   [cider.nrepl.test-session :as session]
   [cider.test-helpers :refer :all]
   [clojure.test :refer :all]
   [nrepl.transport :as transport]
   [cider.test-ns.first-test-ns]))

(use-fixtures :each session/session-fixture)

(defn traced-sample
  "A sample fn to trace; nothing else calls it, so its events are predictable."
  [x]
  (inc x))

(defn traced-thrower
  "A sample fn to trace that throws."
  [x]
  (throw (ex-info "Boom" {:x x})))

(deftest toggle-trace-var-test
  (testing "toggling"
    (is (= {:var-name "#'cider.nrepl.middleware.trace-test/traced-sample" :var-status "traced"}
           (toggle-trace-var {:ns "cider.nrepl.middleware.trace-test" :sym "traced-sample"})))
    (is (= {:var-name "#'cider.nrepl.middleware.trace-test/traced-sample" :var-status "untraced"}
           (toggle-trace-var {:ns "cider.nrepl.middleware.trace-test" :sym "traced-sample"}))))

  (testing "misses"
    (testing "toggle-trace-var-op unresolvable, should return `not-found`"
      (is (= {:var-status "not-found" :status #{:toggle-trace-error :done}}
             (toggle-trace-var {:ns "clojure.core" :sym "mappp"}))))

    (testing "toggle-trace-var-op not traceable var, should return `not-traceable`"
      (is (= {:var-name "#'clojure.core/and" :var-status "not-traceable"}
             (toggle-trace-var {:ns "clojure.core" :sym "and"}))))))

(deftest toggle-trace-ns-test
  (testing "toggling"
    (is (= {:ns-status "traced"}
           (toggle-trace-ns {:ns "orchard.inspect"})))
    (is (= {:ns-status "untraced"}
           (toggle-trace-ns {:ns "orchard.inspect"}))))

  (testing "a namespace orchard doesn't trace should return `not-traceable`"
    (is (= {:ns-status "not-traceable"}
           (toggle-trace-ns {:ns "clojure.core"})))
    (is (not (contains? (set (:traced-nses (list-traced {}))) "clojure.core"))))

  (testing "toggle-trace-ns-op missing ns should return `not-found`"
    (is (= {:ns-status "not-found"}
           (toggle-trace-ns {:ns "clojure.corex"})))))

(deftest integration-tests-var
  (testing "toggling"
    (let [on  (session/message {:op "cider/toggle-trace-var"
                                :ns "cider.test-ns.first-test-ns"
                                :sym "same-name-testing-function"})
          off (session/message {:op "cider/toggle-trace-var"
                                :ns "cider.test-ns.first-test-ns"
                                :sym "same-name-testing-function"})]
      (is+ {:status #{"done"}
            :var-name "#'cider.test-ns.first-test-ns/same-name-testing-function"
            :var-status "traced"}
           on)
      (is+ {:status #{"done"}
            :var-name "#'cider.test-ns.first-test-ns/same-name-testing-function"
            :var-status "untraced"}
           off)))

  (testing "unresolvable"
    (let [var-err (session/message {:op "cider/toggle-trace-var"
                                    :ns "cider.test-ns.first-test-ns"
                                    :sym "missing"})
          ns-err  (session/message {:op "cider/toggle-trace-var"
                                    :ns "cider.test-ns.no-such-ns"
                                    :sym "same-name-testing-function"})]
      (is+ {:status #{"toggle-trace-error" "done"}
            :var-status "not-found"}
           var-err)
      (is+ {:status #{"toggle-trace-error" "done"}}
           ns-err))))

(deftest integration-test-ns
  (testing "toggling"
    (let [on  (session/message {:op "cider/toggle-trace-ns"
                                :ns "cider.test-ns.first-test-ns"})
          off (session/message {:op "cider/toggle-trace-ns"
                                :ns "cider.test-ns.first-test-ns"})]
      (is+ {:status #{"done"} :ns-status "traced"} on)
      (is+ {:status #{"done"} :ns-status "untraced"} off))

    (let [ns-err (session/message {:op "cider/toggle-trace-ns"
                                   :ns "cider.test-ns.missing"})]
      (is+ {:status #{"done"} :ns-status "not-found"} ns-err))))

(deftest list-traced-test
  (testing "lists the currently traced vars and namespaces"
    (untrace-all {}) ; start from a clean slate
    (is (= {:traced-vars [] :traced-nses []} (list-traced {})))
    (toggle-trace-var {:ns "cider.nrepl.middleware.trace-test" :sym "traced-sample"})
    (is (= ["#'cider.nrepl.middleware.trace-test/traced-sample"] (:traced-vars (list-traced {}))))
    (untrace-all {})))

(deftest untrace-all-test
  (testing "untraces every var and namespace and reports the count"
    (untrace-all {}) ; start from a clean slate
    (toggle-trace-var {:ns "cider.nrepl.middleware.trace-test" :sym "traced-sample"})
    (toggle-trace-ns {:ns "cider.test-ns.first-test-ns"})
    (is (pos? (:untraced-count (untrace-all {}))))
    (is (= {:traced-vars [] :traced-nses []} (list-traced {})))))

(deftest integration-test-list-and-untrace-all
  (testing "listing and clearing traces over the session"
    (session/message {:op "cider/untrace-all"}) ; clean slate
    (session/message {:op "cider/toggle-trace-var"
                      :ns "cider.test-ns.first-test-ns"
                      :sym "same-name-testing-function"})
    (let [listed (session/message {:op "cider/list-traced"})]
      (is+ {:status #{"done"}
            :traced-vars ["#'cider.test-ns.first-test-ns/same-name-testing-function"]}
           listed))
    (let [cleared (session/message {:op "cider/untrace-all"})]
      (is+ {:status #{"done"} :untraced-count 1} cleared))
    (let [listed (session/message {:op "cider/list-traced"})]
      (is+ {:status #{"done"}
            :traced-vars empty?
            :traced-nses empty?}
           listed))))

(deftest trace-subscribe-test
  (testing "subscribe streams events for traced calls, unsubscribe stops them"
    (let [sent      (atom [])
          transport (reify transport/Transport
                      (send [this msg] (swap! sent conj msg) this)
                      (recv [_this] nil)
                      (recv [_this _timeout] nil))
          _  (trace-subscribe {:transport transport :id "42" :session "s"})
          id (:cider/trace-subscribe (first @sent))]
      (try
        (is (string? id))
        (toggle-trace-var {:ns "cider.nrepl.middleware.trace-test" :sym "traced-sample"})
        (traced-sample 1)
        (let [events (keep :cider/trace-event @sent)]
          (is (= 2 (count events)) "one call event and one return event")
          (is (= ["call" "return"] (map :phase events)))
          (is (every? #(= "cider.nrepl.middleware.trace-test/traced-sample" (:name %)) events))
          (is (= (:id (first events)) (:id (second events))) "call and return share an id"))
        (finally
          (toggle-trace-var {:ns "cider.nrepl.middleware.trace-test" :sym "traced-sample"})
          (trace-unsubscribe {:subscription id})))
      ;; after unsubscribe the listener is gone, so a further traced call streams nothing
      (reset! sent [])
      (toggle-trace-var {:ns "cider.nrepl.middleware.trace-test" :sym "traced-sample"})
      (with-out-str (traced-sample 1)) ; output mode is back to :repl, swallow its print
      (is (empty? (keep :cider/trace-event @sent)))
      (toggle-trace-var {:ns "cider.nrepl.middleware.trace-test" :sym "traced-sample"}))))

(deftest trace-subscribe-stays-open-test
  (testing "the subscribe request is done when the subscription ends, not before"
    (let [sent      (atom [])
          transport (reify transport/Transport
                      (send [this msg] (swap! sent conj msg) this)
                      (recv [_this] nil)
                      (recv [_this _timeout] nil))
          msg       {:transport transport :session "s"}]
      (handle-trace identity (assoc msg :op "cider/trace-subscribe" :id "1"))
      (let [[{id :cider/trace-subscribe :as reply}] @sent]
        (is (string? id))
        (is (= "1" (:id reply)))
        (is (not (contains? (:status reply) :done)))
        (handle-trace identity (assoc msg :op "cider/trace-unsubscribe" :id "2"
                                      :subscription id))
        (is (= [{:id "1" :status #{:done}}
                {:id "2" :status #{:done} :cider/trace-unsubscribe id}]
               (map #(dissoc % :session) (rest @sent))))
        (testing "and only once"
          (handle-trace identity (assoc msg :op "cider/trace-unsubscribe" :id "3"
                                        :subscription id))
          (is (= ["1" "1" "2" "3"] (map :id @sent))))))))

(deftest trace-subscribe-throw-test
  (testing "a traced call that throws streams a throw event, with what it threw"
    (let [sent      (atom [])
          transport (reify transport/Transport
                      (send [this msg] (swap! sent conj msg) this)
                      (recv [_this] nil)
                      (recv [_this _timeout] nil))
          _  (trace-subscribe {:transport transport :id "42" :session "s"})
          id (:cider/trace-subscribe (first @sent))]
      (try
        (toggle-trace-var {:ns "cider.nrepl.middleware.trace-test" :sym "traced-thrower"})
        (is (thrown? clojure.lang.ExceptionInfo (traced-thrower 1)))
        (let [events (keep :cider/trace-event @sent)]
          (is (= ["call" "throw"] (map :phase events)))
          (is (= "clojure.lang.ExceptionInfo: Boom" (:error (last events))))
          (is (= (:id (first events)) (:id (last events))) "call and throw share an id"))
        (finally
          (toggle-trace-var {:ns "cider.nrepl.middleware.trace-test" :sym "traced-thrower"})
          (trace-unsubscribe {:subscription id}))))))

(deftest trace-subscribe-dead-transport-test
  (testing "a subscription whose transport fails is pruned instead of breaking the traced call"
    (let [sent      (atom [])
          transport (reify transport/Transport
                      (send [this msg]
                        ;; the client goes away once it has subscribed
                        (when (seq @sent)
                          (throw (java.net.SocketException. "Socket closed")))
                        (swap! sent conj msg)
                        this)
                      (recv [_this] nil)
                      (recv [_this _timeout] nil))
          _  (trace-subscribe {:transport transport :id "42" :session "s"})
          id (:cider/trace-subscribe (first @sent))]
      (try
        (toggle-trace-var {:ns "cider.nrepl.middleware.trace-test" :sym "traced-sample"})
        ;; The listener runs inside the traced call, so before the fix the
        ;; write failure escaped into the user's own evaluation.
        (let [result (volatile! nil)]
          ;; Pruning the last subscription flips trace output back to the
          ;; REPL, so the same call's return event prints; swallow it.
          (with-out-str (vreset! result (traced-sample 1)))
          (is (= 2 @result) "the traced call is unaffected by the dead subscriber"))
        (is (not (contains? @@#'cider.nrepl.middleware.trace/subscriptions id))
            "the dead subscription was pruned")
        (finally
          (toggle-trace-var {:ns "cider.nrepl.middleware.trace-test" :sym "traced-sample"})
          (trace-unsubscribe {:subscription id}))))))

(deftest deprecated-ops-test
  (testing "Deprecated 'toggle-trace-var' op still works"
    (let [on  (session/message {:op "toggle-trace-var"
                                :ns "cider.test-ns.first-test-ns"
                                :sym "same-name-testing-function"})
          off (session/message {:op "toggle-trace-var"
                                :ns "cider.test-ns.first-test-ns"
                                :sym "same-name-testing-function"})]
      (is+ {:status #{"done"} :var-status "traced"} on)
      (is+ {:status #{"done"} :var-status "untraced"} off)))

  (testing "Deprecated 'toggle-trace-ns' op still works"
    (let [on  (session/message {:op "toggle-trace-ns"
                                :ns "cider.test-ns.first-test-ns"})
          off (session/message {:op "toggle-trace-ns"
                                :ns "cider.test-ns.first-test-ns"})]
      (is+ {:status #{"done"} :ns-status "traced"} on)
      (is+ {:status #{"done"} :ns-status "untraced"} off))))
