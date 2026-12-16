(ns cider.nrepl.middleware.tap-test
  (:require
   [cider.nrepl.middleware.tap :refer :all]
   [clojure.test :refer :all]
   [nrepl.transport :as transport]))

(defn- wait-for
  "Poll PRED (for up to ~1s) until it returns truthy; return that or nil.
  `tap>' delivers values asynchronously on a dedicated thread, so tests have
  to wait for the streamed message rather than assert immediately."
  [pred]
  (loop [n 0]
    (or (pred)
        (when (< n 100)
          (Thread/sleep 10)
          (recur (inc n))))))

(defn- capturing-transport [sent]
  (reify transport/Transport
    (send [this msg] (swap! sent conj msg) this)
    (recv [_this] nil)
    (recv [_this _timeout] nil)))

(defn- subscribe!
  "Subscribe with a transport that puts what it's sent in the atom `sent`, and
  return the id of the subscription."
  [sent]
  (tap-subscribe {:transport (capturing-transport sent) :id "1" :session "s"})
  (:cider/tap-subscribe (first @sent)))

(deftest tap-subscribe-test
  (testing "subscribe streams tapped values; unsubscribe stops them"
    (let [sent (atom [])
          id (subscribe! sent)]
      (try
        (is (string? id))
        (tap> {:hello 42})
        (is (wait-for #(seq (keep :cider/tap-value @sent)))
            "the tapped value was streamed")
        (let [event (first (keep :cider/tap-value @sent))]
          (is (string? (:summary event)))
          (is (re-find #":hello" (:summary event)))
          (is (= "clojure.lang.PersistentArrayMap" (:type event)))
          (is (= 1 (:count event)))
          (is (integer? (:idx event)))

          (testing "tap-inspect renders a retained value by its idx"
            (let [resp (tap-inspect {:idx (str (:idx event)) :session (atom {}) :id "2"})]
              (is (string? (:value resp)))
              (is (re-find #"42" (:value resp)))))

          (testing "tap-inspect on an unknown idx reports it isn't retained"
            (is (= #{:tap-value-not-retained}
                   (:status (tap-inspect {:idx "999999" :session (atom {}) :id "3"}))))))
        (finally
          (tap-unsubscribe {:subscription id})))

      (testing "after unsubscribe no further values are streamed"
        (reset! sent [])
        (tap> {:ignored true})
        (is (nil? (wait-for #(seq (keep :cider/tap-value @sent)))))))))

(deftest tap-subscribe-stays-open-test
  (testing "the subscribe request is done when the subscription ends, not before"
    (let [sent (atom [])
          msg  {:transport (capturing-transport sent) :session "s"}]
      (handle-tap identity (assoc msg :op "cider/tap-subscribe" :id "1"))
      (let [[{id :cider/tap-subscribe :as reply}] @sent]
        (is (string? id))
        (is (= "1" (:id reply)))
        (is (not (contains? (:status reply) :done)))
        (handle-tap identity (assoc msg :op "cider/tap-unsubscribe" :id "2"
                                    :subscription id))
        (is (= [{:id "1" :status #{:done}}
                {:id "2" :status #{:done} :cider/tap-unsubscribe id}]
               (map #(dissoc % :session) (rest @sent))))
        (testing "and only once"
          (handle-tap identity (assoc msg :op "cider/tap-unsubscribe" :id "3"
                                      :subscription id))
          (is (= ["1" "1" "2" "3"] (map :id @sent))))))))

(deftest tap-subscribe-dead-transport-test
  (testing "a subscription whose transport fails is pruned"
    (let [sent (atom [])
          transport (reify transport/Transport
                      (send [this msg]
                        ;; the client goes away once it has subscribed
                        (when (seq @sent)
                          (throw (java.net.SocketException. "Socket closed")))
                        (swap! sent conj msg)
                        this)
                      (recv [_this] nil)
                      (recv [_this _timeout] nil))
          _ (tap-subscribe {:transport transport :id "1" :session "s"})
          id (:cider/tap-subscribe (first @sent))]
      (try
        (tap> :doomed)
        (is (wait-for #(not (contains? @@#'cider.nrepl.middleware.tap/subscriptions id)))
            "the dead subscription was pruned")
        (finally
          (tap-unsubscribe {:subscription id}))))))

(deftest tap-unprintable-value-test
  (testing "a value that can't be printed is summarized by its type, and later taps keep coming"
    (let [sent (atom [])
          id (subscribe! sent)]
      (try
        (tap> (map #(/ 1 %) [0]))
        (tap> :after)
        (is (wait-for #(= 2 (count (keep :cider/tap-value @sent)))))
        (let [[unprintable after] (keep :cider/tap-value @sent)]
          (is (= "clojure.lang.LazySeq" (:type unprintable)))
          (is (= "#<clojure.lang.LazySeq>" (:summary unprintable)))
          (is (= ":after" (:summary after))))
        (finally
          (tap-unsubscribe {:subscription id}))))))

(deftest tap-retention-test
  (let [sent-1 (atom [])
        sent-2 (atom [])
        subscribe subscribe!
        id-1 (subscribe sent-1)
        id-2 (subscribe sent-2)
        retained #(:vals @@#'cider.nrepl.middleware.tap/retained)]
    (try
      (tap> {:kept :once})
      (is (wait-for #(and (seq (keep :cider/tap-value @sent-1))
                          (seq (keep :cider/tap-value @sent-2)))))
      (testing "a value is retained once, whoever is subscribed"
        (is (= 1 (count (filter #{{:kept :once}} (vals (retained))))))
        (is (= (:idx (first (keep :cider/tap-value @sent-1)))
               (:idx (first (keep :cider/tap-value @sent-2))))))
      (testing "the values stay while a subscription is left"
        (tap-unsubscribe {:subscription id-1})
        (is (seq (retained))))
      (finally
        (tap-unsubscribe {:subscription id-1})
        (tap-unsubscribe {:subscription id-2})))
    (testing "the values go with the last subscription"
      (is (empty? (retained))))))
