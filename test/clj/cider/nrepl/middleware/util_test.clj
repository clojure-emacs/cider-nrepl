(ns cider.nrepl.middleware.util-test
  (:require
   [cider.nrepl.middleware.util :as util]
   [clojure.test :refer :all]))

(deftest msg->var-test
  (testing "resolves the var named by the msg's :ns and :sym (as strings)"
    (is (= #'clojure.core/map (util/msg->var {:ns "clojure.core" :sym "map"}))))
  (testing "coerces symbols too"
    (is (= #'clojure.core/map (util/msg->var {:ns 'clojure.core :sym 'map}))))
  (testing "returns nil when the symbol doesn't resolve"
    (is (nil? (util/msg->var {:ns "clojure.core" :sym "definitely-not-a-var"})))))

(deftest stream-test
  (let [sent (atom [])
        transport (reify nrepl.transport.Transport
                    (send [this msg] (swap! sent conj msg) this)
                    (recv [_this] nil)
                    (recv [_this _timeout] nil))
        stream (util/stream {:transport transport :id "1"})]
    (testing "responses go out on the request, which stays open"
      (is (util/stream-send stream :value 1))
      (is (= [{:id "1" :value 1}] @sent)))
    (testing "ending it sends the done, once"
      (util/end-stream stream)
      (util/end-stream stream)
      (is (= [{:id "1" :status #{:done}}] (rest @sent))))
    (testing "nothing goes out on it after that"
      (is (not (util/stream-send stream :value 2)))
      (is (= 2 (count @sent))))))
