(ns cider.nrepl.middleware.cljs-complete-test
  (:require
   [cider.nrepl.piggieback-test :refer [piggieback-fixture]]
   [cider.nrepl.test-session :as session]
   [clojure.test :refer :all]))

(use-fixtures :once piggieback-fixture)

(deftest cljs-complete-test
  (let [response (session/message {:op "cider/complete"
                                   :prefix ""})]
    (is (= #{"done"} (:status response)))
    (is (sequential? (:completions response)))
    (is (every? map? (:completions response))))

  (let [response (session/message {:op "cider/complete"
                                   :prefix "defpro"})
        candidate (first (:completions response))]
    (is (= "defprotocol" (:candidate candidate)))
    (is (= "cljs.core" (:ns candidate)))
    (is (= "macro" (:type candidate))))

  (testing "function metadata"
    (let [response (session/message {:op "cider/complete"
                                     :prefix "assoc"
                                     :extra-metadata ["arglists" "doc"]})
          candidate (first (:completions response))]
      (is (= '("[coll k v]" "[coll k v & kvs]") (:arglists candidate)))
      (is (string? (:doc candidate)))))

  (testing "macro metadata"
    (let [response (session/message {:op "cider/complete"
                                     :prefix "defprot"
                                     :extra-metadata ["arglists" "doc"]})
          candidate (first (:completions response))]
      (is (= '("[psym & doc+methods]") (:arglists candidate)))
      (is (string? (:doc candidate)))))

  (testing "boolean metadata"
    (session/message {:op "eval"
                      :code "(defn ^{:deprecated \"0.9\" :private false} flagged-by-version [x] x)"})
    (let [response (session/message {:op "cider/complete"
                                     :ns "cljs.user"
                                     :prefix "flagged-by-vers"
                                     :extra-metadata ["deprecated" "private" "fn-var" "line"]})
          candidate (first (:completions response))]
      (is (= #{"done"} (:status response)))
      (is (= "flagged-by-version" (:candidate candidate)))
      (is (= "true" (:deprecated candidate)))
      (is (= "true" (:fn-var candidate)))
      (is (not (contains? candidate :private))))))

(deftest cljs-complete-with-suitable-test
  (testing "js global completion"
    (let [response (session/message {:op "cider/complete"
                                     :ns "cljs.user"
                                     :prefix "js/Ob"
                                     :enhanced-cljs-completion? "t"})
          candidates (:completions response)]
      (is (= [{:candidate "js/Object", :ns "js", :type "function"}] candidates))))

  (testing "manages context state"
    (session/message {:op "cider/complete"
                      :ns "cljs.user"
                      :prefix ".xxxx"
                      :context "(__prefix__ js/Object)"
                      :enhanced-cljs-completion? "t"})
    (let [response (session/message {:op "cider/complete"
                                     :ns "cljs.user"
                                     :prefix ".key"
                                     :context ":same"
                                     :enhanced-cljs-completion? "t"})
          candidates (:completions response)]
      (is (= [{:ns "js/Object", :candidate ".keys" :type "function"}] candidates))))

  (testing "no suitable completions without enhanced-cljs-completion? flag"
    (let [response (session/message {:op "cider/complete"
                                     :ns "cljs.user"
                                     :prefix "js/Ob"})
          candidates (:completions response)]
      (is (empty? candidates))))
  (testing "local bindings"
    (let [response (session/message {:op "cider/complete"
                                     :ns "cljs.user"
                                     :prefix "ba"
                                     ;; Including `quux :quux` helps ensuring that only
                                     ;; bindings with the specified prefix (ba*) will be
                                     ;; suggested, instead of all the local bindings.
                                     :context "(defn foo [bar] (let [baz :baz, quux :quux] (str __prefix__)))"
                                     :enhanced-cljs-completion? "t"})
          candidates (:completions response)]
      ;; Assert on the local candidates specifically: the prefix `ba` may also
      ;; match core vars that differ across ClojureScript versions (e.g.
      ;; `cljs.core/bases` was added in 1.12), but the locals must be exactly
      ;; `bar`/`baz` - `quux` is excluded, proving the prefix is respected.
      (is (= [{:candidate "bar", :type "local"} {:candidate "baz", :type "local"}]
             (filter (comp #{"local"} :type) candidates))))))

(deftest cljs-complete-doc-test
  (testing "no suitable documentation can be found"
    (let [response (session/message {:op "cider/complete-doc" :sym "tru"})]
      (is (= (:status response) #{"done"}))
      (is (empty? (:completion-doc response)) "an unknown symbol should have empty doc.")))

  (testing "suitable documentation for a symbol"
    (let [response (session/message {:op "cider/complete-doc" :sym "map"})]
      (is (= (:status response) #{"done"}))
      (is (re-find #"\(\[f\] \[f coll\] \[f c1 c2\] \[f c1 c2 c3\] \[f c1 c2 c3 & colls\]\)" (:completion-doc response)) "should return the \"map\" docstring")))

  (testing "suitable documentation for a macro symbol"
    (let [response (session/message {:op "cider/complete-doc" :sym "when"})]
      (is (= (:status response) #{"done"}))
      (is (re-find #"\(\[test & body\]\)" (:completion-doc response)) "should return the \"when\" docstring"))))
