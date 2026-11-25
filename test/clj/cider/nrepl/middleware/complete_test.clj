(ns cider.nrepl.middleware.complete-test
  (:require
   [cider.nrepl.middleware.complete :as c]
   [cider.nrepl.test-session :as session]
   [cider.test-helpers :refer :all]
   [clojure.test :refer :all]
   [matcher-combinators.matchers :as mc]))

(use-fixtures :each session/session-fixture)

(deftest complete
  (testing "blank"
    (is+ {:status #{"done"}
          :completions (mc/seq-of map?)}
         (session/message {:op "cider/complete"
                           :ns "user"
                           :prefix ""})))

  (testing "basic usage"
    (is+ {:status #{"done"}
          :completions [{:candidate "filter" :ns "clojure.core" :priority 31}
                        {:candidate "filterv" :ns "clojure.core" :priority 31}]}
         (session/message {:op "cider/complete"
                           :ns "user"
                           :prefix "filt"})))

  (testing "function arglists"
    (is+ {:arglists '("[x y]") :ns "clojure.core", :candidate "unchecked-add", :type "function"}
         (-> (session/message {:op "cider/complete"
                               :ns "user"
                               :prefix "unchecked-a"
                               :extra-metadata ["arglists"]})
             :completions first)))

  (testing "function metadata"
    (is+ {:arglists ["[map key val]" "[map key val & kvs]"]
          :doc string?}
         (first (:completions (session/message {:op "cider/complete"
                                                :ns "user"
                                                :prefix "assoc"
                                                :extra-metadata ["arglists" "doc"]})))))

  (testing "deprecated and private flags"
    (is+ {:candidate "replicate" :deprecated "true"}
         (first (:completions (session/message {:op "cider/complete"
                                                :ns "user"
                                                :prefix "replic"
                                                :extra-metadata ["deprecated"]}))))
    (is+ {:candidate "#'clojure.core/spread" :private "true"}
         (first (:completions (session/message {:op "cider/complete"
                                                :ns "user"
                                                :prefix "#'clojure.core/sprea"
                                                :extra-metadata ["private"]})))))

  (testing "a flag with a value that isn't a boolean"
    (session/message {:op "eval"
                      :code "(def ^{:deprecated \"0.9\" :private false} flagged-by-version 1)"})
    (let [candidate (first (:completions (session/message {:op "cider/complete"
                                                           :ns "user"
                                                           :prefix "flagged-by-vers"
                                                           :extra-metadata ["deprecated" "private"]})))]
      (is+ {:candidate "flagged-by-version" :deprecated "true"} candidate)
      (is (not (contains? candidate :private)))))

  (testing "default sorting"
    (is+ (mc/prefix [{:candidate "map"}
                     {:candidate "map?"}
                     {:candidate "mapv"}
                     {:candidate "mapcat"}])
         (:completions (session/message {:op "cider/complete"
                                         :ns "user"
                                         :prefix "map"}))))

  (testing "by-name sorting"
    (is+ (mc/prefix [{:candidate "map"}
                     {:candidate "map-entry?"}
                     {:candidate "map-indexed"}
                     {:candidate "map?"}])
         (:completions (session/message {:op "cider/complete"
                                         :ns "user"
                                         :prefix "map"
                                         :sort-order "by-name"}))))

  (testing "macro metadata"
    (is+ {:arglists ["[name & opts+sigs]"]
          :doc string?}
         (first (:completions (session/message {:op "cider/complete"
                                                :ns "user"
                                                :prefix "defprot"
                                                :extra-metadata ["arglists" "doc"]})))))

  (testing "Clojure 1.12 qualified methods"
    (when (or (> (:major *clojure-version*) 1)
              (>= (:minor *clojure-version*) 12))
      (is+ {:candidate "Thread/.interrupt", :type "method"}
           (first (:completions (session/message {:op "cider/complete"
                                                  :ns "user"
                                                  :prefix "Thread/.int"})))))))

(deftest bencodable-test
  (testing "flags that are set go out as \"true\", the others are left out"
    (is (= {:candidate "x" :deprecated "true" :macro "true"}
           (#'c/bencodable {:candidate "x" :deprecated "0.9" :private false
                            :macro true :fn-var false :doc nil}))))
  (testing "the rest of a candidate is left alone, or turned into a string"
    (is (= {:candidate "x" :type :function :ns "user" :priority 31
            :arglists '("[x]") :line 3 :tag 'String :added "1.5"}
           (#'c/bencodable {:candidate "x" :type :function :ns "user" :priority 31
                            :arglists '("[x]") :line 3 :tag 'String :added 1.5})))))

(deftest complete-doc-test
  (testing "blank"
    (is+ {:status #{"done"}
          :completion-doc empty?}
         (session/message {:op "cider/complete-doc" :sym ""})))

  (testing "basic usage"
    (is+ {:status #{"done"}
          :completion-doc #"^clojure.core/true\?"}
         (session/message {:op "cider/complete-doc" :sym "true?"}))))

(deftest complete-flush-caches-test
  (testing "basic usage"
    (let [response (session/message {:op "cider/complete-flush-caches"})]
      (is (= (:status response) #{"done"})))))

(deftest error-handling-test
  (testing "complete op error handling"
    (with-redefs [c/complete (fn [& _] (throw (Exception. "complete-exc")))]
      (is+ {:ex "class java.lang.Exception"
            :status #{"cider/complete-error" "done"}
            :err #"^java.lang.Exception: complete-exc"
            :pp-stacktrace some?}
           (session/message {:op "cider/complete" :ns "doesn't matter" :prefix "fake"}))))

  (testing "complete-doc op error handling"
    (with-redefs [c/completion-doc (fn [& _] (throw (Exception. "complete-doc-exc")))]
      (is+ {:ex "class java.lang.Exception"
            :status #{"cider/complete-doc-error" "done"}
            :err #"^java.lang.Exception: complete-doc-exc"
            :pp-stacktrace some?}
           (session/message {:op "cider/complete-doc" :sym "doesn't matter"})))))

(deftest deprecated-ops-test
  (testing "Deprecated 'complete' op still works"
    (is+ {:status #{"done"}
          :completions [{:candidate "filter" :ns "clojure.core" :priority 31}
                        {:candidate "filterv" :ns "clojure.core" :priority 31}]}
         (session/message {:op "complete"
                           :ns "user"
                           :prefix "filt"})))

  (testing "Deprecated 'complete-doc' op still works"
    (is+ {:status #{"done"}
          :completion-doc #"^clojure.core/true\?"}
         (session/message {:op "complete-doc" :sym "true?"})))

  (testing "Deprecated 'complete-flush-caches' op still works"
    (let [response (session/message {:op "complete-flush-caches"})]
      (is (= (:status response) #{"done"})))))
