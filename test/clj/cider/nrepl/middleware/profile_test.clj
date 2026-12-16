(ns cider.nrepl.middleware.profile-test
  (:require
   [cider.nrepl.test-session :as session]
   [cider.test-helpers :refer :all]
   [clojure.test :refer :all]
   [matcher-combinators.matchers :as mc]
   [orchard.profile]))

(defn- with-clear-and-unprofile [f]
  (orchard.profile/clear)
  (orchard.profile/unprofile-all)
  (try
    (f)
    (finally
      (orchard.profile/unprofile-all))))

(use-fixtures :each session/session-fixture with-clear-and-unprofile)

(deftest toggle-profile-test
  (testing "profile toggling"
    (is+ {:value ["profiled"] :status #{"done"}}
         (session/message {:op  "cider/profile-toggle-var"
                           :ns  "clojure.core"
                           :sym "zipmap"}))
    (is+ {:value ["unprofiled"] :status #{"done"}}
         (session/message {:op  "cider/profile-toggle-var"
                           :ns  "clojure.core"
                           :sym "zipmap"}))))

(deftest profile-summary-test
  (testing "Var profile sumary"
    (session/message {:op  "cider/profile-toggle-var"
                      :ns  "clojure.core"
                      :sym "zipmap"})
    (is (= {:a 1 :b 2 :c 3} (zipmap [:a :b :c] [1 2 3])))
    (is+ {:status #{"done"}
          :value [(mc/via read-string
                          (mc/prefix ["Class: " [:value "clojure.lang.ArraySeq" 0] [:newline]
                                      "Count: " "1" [:newline] [:newline]
                                      "--- Contents:" [:newline] [:newline]]))]}
         (session/message {:op "cider/profile-summary"}))))

(deftest empty-profile-summary-test
  (testing "nothing profiled yet"
    (is+ {:status #{"done"}
          :value [(mc/via read-string
                          (mc/embeds ["Count: " "0"]))]}
         (session/message {:op "cider/profile-summary"})))
  (testing "a var profiled, but not called yet"
    (session/message {:op  "cider/profile-toggle-var"
                      :ns  "clojure.core"
                      :sym "zipmap"})
    (is+ {:status #{"done"}}
         (session/message {:op "cider/profile-summary"}))))

(deftest profile-and-unprofile-test
  (let [zipmap {:ns "clojure.core" :sym "zipmap"}
        profiled {:value ["profiled"] :status #{"done"}}
        unprofiled {:value ["unprofiled"] :status #{"done"}}]
    (testing "a var is profiled, however many times it's asked for"
      (is+ profiled (session/message (assoc zipmap :op "cider/profile")))
      (is+ profiled (session/message (assoc zipmap :op "cider/profile")))
      (is+ {:vars ["clojure.core/zipmap"] :namespaces [] :status #{"done"}}
           (session/message {:op "cider/profile-list"})))
    (testing "and unprofiled the same way"
      (is+ unprofiled (session/message (assoc zipmap :op "cider/unprofile")))
      (is+ unprofiled (session/message (assoc zipmap :op "cider/unprofile")))
      (is+ {:vars [] :namespaces []}
           (session/message {:op "cider/profile-list"})))
    (testing "a namespace is the target when there's no sym"
      (is+ profiled (session/message {:op "cider/profile" :ns "clojure.string"}))
      (is+ {:vars #(some #{"clojure.string/join"} %)
            :namespaces ["clojure.string"]}
           (session/message {:op "cider/profile-list"}))
      (is+ unprofiled (session/message {:op "cider/unprofile" :ns "clojure.string"}))
      (is+ {:vars [] :namespaces []}
           (session/message {:op "cider/profile-list"})))
    (testing "unprofile without a target stops all the profiling"
      (session/message (assoc zipmap :op "cider/profile"))
      (session/message {:op "cider/profile" :ns "clojure.string"})
      (is+ unprofiled (session/message {:op "cider/unprofile"}))
      (is+ {:vars [] :namespaces []}
           (session/message {:op "cider/profile-list"})))
    (testing "what can't be profiled is refused"
      (is+ {:status #{"done" "profile-no-target"}}
           (session/message {:op "cider/profile"}))
      (is+ {:status #{"done" "profile-no-such-var"}}
           (session/message {:op "cider/profile" :ns "clojure.core" :sym "no-such-var"}))
      (is+ {:status #{"done" "profile-no-such-ns"}}
           (session/message {:op "cider/profile" :ns "no.such.ns"}))
      (is+ {:status #{"done" "profile-no-such-ns"}}
           (session/message {:op "cider/unprofile" :ns "no.such.ns"}))
      (is+ {:status #{"done" "profile-invalid-var"}}
           (session/message {:op "cider/profile" :ns "clojure.core" :sym "*out*"}))
      (is+ {:status #{"done" "profile-invalid-ns"}}
           (session/message {:op "cider/profile" :ns "clojure.core"})))))

(deftest toggle-profile-ns-test
  (testing "toggling profile ns"
    (is+ {:value ["profiled"] :status #{"done"}}
         (session/message {:op  "cider/profile-toggle-ns"
                           :ns  "clojure.string"}))
    (is+ {:value ["unprofiled"] :status #{"done"}}
         (session/message {:op  "cider/profile-toggle-ns"
                           :ns  "clojure.string"}))))
