(ns cider.nrepl.middleware.cljs-tap-test
  (:require
   [cider.nrepl]
   [cider.nrepl.piggieback-test :refer [piggieback-fixture]]
   [cider.nrepl.test-session :as session]
   [clojure.test :refer :all]))

(use-fixtures :once piggieback-fixture)

;; The runtime helper (`cider.nrepl.cljs.tap') is loaded into and run inside the
;; ClojureScript runtime, so it's referenced via string `:code' rather than as a
;; required (JVM) namespace.

(deftest cljs-tap-runtime-helper-test
  ;; The JVM side can't see cljs taps, so it polls this runtime helper.  Exercise
  ;; the helper end-to-end in the node runtime: register the tap, `tap>` a value,
  ;; and drain an EDN-safe summary.
  (session/message {:op "eval" :code "(require 'cider.nrepl.cljs.tap)"})
  (session/message {:op "eval" :code "(cider.nrepl.cljs.tap/start!)"})
  (session/message {:op "eval" :code "(tap> {:hello 42})"})
  ;; `tap>` dispatches on the next event-loop tick (setTimeout 0); a further
  ;; round-trip to the runtime lets that fire before we drain.
  (session/message {:op "eval" :code ":flush"})
  (testing "a tapped value is buffered and drained as a summary"
    (let [value (first (:value (session/message
                                {:op "eval" :code "(cider.nrepl.cljs.tap/drain)"})))]
      (is (re-find #":hello 42" value))
      (is (re-find #"\"map\"" value))))
  (testing "drain clears the buffer"
    (let [value (first (:value (session/message
                                {:op "eval" :code "(cider.nrepl.cljs.tap/drain)"})))]
      (is (= "[]" value))))
  (testing "stop! removes the handler so further taps aren't buffered"
    (session/message {:op "eval" :code "(cider.nrepl.cljs.tap/stop!)"})
    (session/message {:op "eval" :code "(tap> :ignored)"})
    (session/message {:op "eval" :code ":flush"})
    (let [value (first (:value (session/message
                                {:op "eval" :code "(cider.nrepl.cljs.tap/drain)"})))]
      (is (= "[]" value)))))

(deftest tap-middleware-order-test
  (testing "the tap middleware sits above piggieback's, which has to see the evals it sends"
    (is (contains? (:expects (:nrepl.middleware/descriptor (meta #'cider.nrepl/wrap-tap)))
                   (resolve 'cider.piggieback/wrap-cljs-repl)))))

(defn- take-responses
  "The first `n` of `responses`, or fewer if they don't come within 10s."
  [n responses]
  (let [taken (atom [])
        taker (future (doseq [r (take n responses)] (swap! taken conj r)))]
    (deref taker 10000 nil)
    @taken))

(deftest cljs-tap-subscribe-test
  (let [responses (session/message {:op "cider/tap-subscribe"} false)
        [{id :cider/tap-subscribe :as reply}] (take-responses 1 responses)]
    (testing "the subscribe request answers with the id and stays open"
      (is (string? id))
      (is (not (contains? (set (:status reply)) "done"))))
    (testing "a tapped value is streamed on it"
      (session/message {:op "eval" :code "(tap> {:streamed 42})"})
      (is (re-find #":streamed 42"
                   (str (:cider/tap-value (second (take-responses 2 responses)))))))
    (testing "and it's done once the subscription ends"
      (is (= #{"done"} (set (:status (session/message {:op "cider/tap-unsubscribe"
                                                       :subscription id})))))
      (is (= ["done"] (:status (last (take-responses 3 responses))))))))
