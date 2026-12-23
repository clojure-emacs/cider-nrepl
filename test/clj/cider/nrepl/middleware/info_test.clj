(ns cider.nrepl.middleware.info-test
  (:require
   [cider.nrepl.middleware.info :as info]
   [cider.nrepl.test-session :as session]
   [cider.test-helpers :refer :all]
   [clojure.data]
   [clojure.string :as str]
   [clojure.test :refer :all]
   [matcher-combinators.matchers :as matchers]
   [orchard.java.source-files]
   [orchard.misc :as misc])
  ;; These classes declare methods that share a name; they're imported so the
  ;; eldoc/info tests can introspect the same-named methods across them. The
  ;; import is used at runtime (via ns introspection), not in Clojure source.
  #_{:clj-kondo/ignore [:unused-import]}
  (:import (cider.nrepl.test AnotherTestClass TestClass YetAnotherTest)))

(defprotocol FormatResponseTest
  (proto-foo [this])
  (proto-bar [this] "baz"))

(def jdk-sources-present?
  "Is Java sources files available on the classpath?"
  (boolean (orchard.java.source-files/class->source-file-url Thread)))

(def argnames?
  "Are the names of the parameters of Java methods known? They're parsed out
  of the sources, which takes JDK 11."
  (and jdk-sources-present? (>= misc/java-api-version 11)))

(deftest format-response-test
  (is+ {"javadoc" #"^(https?|file|jar|zip):"} ; resolved either locally or online
       (-> (info/info {:class "java.lang.Object" :member "toString"})
           (info/format-response)))

  (is (info/format-response (info/info {:ns "cider.nrepl.middleware.info" :sym "clojure.core"})))

  (is (-> (info/info {:ns "cider.nrepl.middleware.info" :sym "clojure.core"})
          (dissoc :file)
          (info/format-response)))

  (is (info/format-response (info/info {:ns "cider.nrepl.middleware.info" :sym "clojure.core//"})))
  (is (info/format-response (info/info {:ns "cider.nrepl.middleware.info" :sym "clojure.core/+"})))
  ;; used to crash, sym is parsed as a class name
  (is (nil? (info/format-response (info/info {:ns "cider.nrepl.middleware.info" :sym "notincanter.core"}))))
  ;; unfound nses should fall through
  (is (nil? (info/format-response (info/info {:ns "cider.nrepl.middleware.nonexistent-namespace" :sym "a-var"}))))
  ;; protocol docstring
  (is+ {"doc" matchers/absent}
       (info/format-response (info/info {:ns "cider.nrepl.middleware.info-test" :sym "proto-foo"})))
  (is+ {"doc" "baz"}
       (info/format-response (info/info {:ns "cider.nrepl.middleware.info-test" :sym "proto-bar"}))))

(deftest response-test
  (let [v (ns-resolve 'cider.nrepl.middleware.info 'assoc)
        {:keys [arglists column line added static doc]} (meta v)]
    (is (= {"ns" "clojure.core"
            "name" "assoc"
            "arglists-str" (->> (map pr-str arglists)
                                (str/join \newline))
            "column" column
            "added" added
            "static" (str static)
            "doc" doc
            "line" line
            "resource" "clojure/core.clj"}
           (-> {:ns "cider.nrepl.middleware.info" :sym "assoc"}
               info/info
               info/format-response
               (dissoc "file" "see-also"))))))

(defn var-with-custom-meta
  {:custom/meta 1}
  [foo]
  :bar)

(deftest info-test
  ;; handle zero-length input
  (is (nil? (info/info {:ns (str (ns-name *ns*)) :sym ""})))
  (is (nil? (info/info {:ns "" :sym ""})))
  (is (nil? (info/info {:ns "cider.nrepl.middleware.info-test"
                        :class "Thread"})))

  (is (nil? (info/info {:class "java.lang.Thread" :member "false123"})))

  (is (nil? (info/info {:sym "ns-resolve"}))
      "A `:ns` is needed for Clojure queries")

  (is (contains? (info/info {:ns (-> ::_ namespace str)
                             :sym "ns-resolve"})
                 :doc))

  (testing "`:var-meta-allowlist`"
    (let [base-keys [:ns :name :file :arglists :line :column]]
      (is (= base-keys (keys (info/info {:ns (-> ::_ namespace str)
                                         :sym "var-with-custom-meta"}))))
      (is (= (conj base-keys :custom/meta)
             (keys (info/info {:ns (-> ::_ namespace str)
                               :sym "var-with-custom-meta"
                               :var-meta-allowlist [:custom/meta]}))))))

  (is (= (info/info {:ns (-> ::_ namespace str)
                     :sym "ns-resolve"})
         (info/info {:ns (-> ::_ namespace str)
                     :context "(let [v \"\"] \n (__prefix__ v))"
                     :sym "ns-resolve"}))
      "The context is ignored for non-Java queries")

  (is (nil? (info/info {:class "Thread" :member "checkAccess"}))
      "A non-fully qualified class won't be resolved")
  (is (some? (info/info {:class "java.lang.Thread" :member "checkAccess"})))
  (is (some? (info/info {:ns (-> ::_ namespace str) :class "Thread" :member "checkAccess"}))
      "A `:ns` can help resolving a non-fully qualified class")
  (let [false-ns "a123"]
    (remove-ns (symbol false-ns))
    (is (nil? (info/info {:ns false-ns :class "Thread" :member "checkAccess"}))
        "A non-existing ns won't help resolving a non-fully qualified class"))

  (testing "A `:context` can disambiguate input, reducing the `:candidates` to just one"
    (is+ {:candidates {'java.lang.String some?
                       'java.lang.StringBuffer some?
                       'java.lang.StringBuilder some?}}
         (info/info {:ns (str *ns*) :symbol ".codePointCount"}))
    (is+ {:candidates matchers/absent
          :class `String}
         (info/info {:ns (str *ns*) :symbol ".codePointCount" :context "(let [v \"\"] \n (__prefix__ v))"}))
    (is+ {:added "1.0", :ns 'clojure.core, :name '.., :file "clojure/core.clj"}
         (info/info {:ns (str *ns*) :symbol ".." :context "(let [v \"\"] \n (__prefix__ v))"})
         "The context is ignored for the special form `..`")))

;; Used below in an integration test
(def ^{:protocol #'clojure.data/Diff} junk-protocol-client nil)

(defn testing-function
  "This is used for testing"
  [a b c]
  (+ a b c))

(defmacro testing-macro
  "a macro for testing"
  [pred a b]
  `(if (not ~pred) ~a ~b))

(use-fixtures :each session/session-fixture)
(deftest integration-test
  (testing "info op"
    (testing "get info of a clojure function"
      (is+ {:status       #{"done"}
            :ns           "cider.nrepl.middleware.info-test"
            :name         "testing-function"
            :arglists-str "[a b c]"
            :macro        matchers/absent
            :doc          "This is used for testing"
            :spec         matchers/absent}
           (session/message {:op "cider/info" :sym "testing-function" :ns "cider.nrepl.middleware.info-test"})))

    (testing "get info of a clojure macro"
      (is+ {:status       #{"done"}
            :ns           "cider.nrepl.middleware.info-test"
            :name         "testing-macro"
            :arglists-str "[pred a b]"
            :macro        "true"
            :doc          "a macro for testing"
            :spec         matchers/absent}
           (session/message {:op "cider/info" :sym "testing-macro" :ns "cider.nrepl.middleware.info-test"})))

    (when jdk-sources-present?
      (testing "'fragments' attributes are returned"
        (let [{:keys [doc-fragments doc-first-sentence-fragments doc-block-tags-fragments]
               :as response}
              (session/message {:op "cider/info"
                                :class "java.lang.Thread"
                                :member "sleep"})]
          (testing (pr-str response)
            (doseq [f [doc-fragments doc-first-sentence-fragments doc-block-tags-fragments]]
              (is (vector? f))
              (is (map? (first f))))
            (is (= #{"done"} (:status response)))))))

    (testing "get info of a java instance method with return value"
      (is+ {:status       #{"done"}
            :class        "cider.nrepl.test.TestClass"
            :member       "getInt"
            :arglists-str "[this]"
            :argtypes     []
            :returns      "int"
            :modifiers    "#{:public}"
            :javadoc      (if (= misc/java-api-version 8)
                            "cider/nrepl/test/TestClass.html#getInt--"
                            "cider/nrepl/test/TestClass.html#getInt()")}
           (session/message {:op "cider/info"
                             :class "cider.nrepl.test.TestClass"
                             :member "getInt"})))

    (testing "get info of a private java class method, void return"
      (is+ {:status       #{"done"}
            :class        "cider.nrepl.test.TestClass"
            :member       "doSomething"
            ;; Java source parsing is only supported in JDK11+.
            :arglists-str (if (> misc/java-api-version 8)
                            "[a b c]" some?)
            :argtypes     ["int" "int" "java.lang.String"]
            :returns      "void"
            :modifiers    "#{:private :static}"
            :javadoc      (if (= misc/java-api-version 8)
                            "cider/nrepl/test/TestClass.html#doSomething-int-int-java.lang.String-"
                            "cider/nrepl/test/TestClass.html#doSomething(int,int,java.lang.String)")}
           (session/message {:op "cider/info"
                             :class "cider.nrepl.test.TestClass"
                             :member "doSomething"})))

    (testing "get info of a java method"
      (is+ {:status       #{"done"}
            :class        "java.lang.StringBuilder"
            :member       "capacity"
            :arglists-str "[this]"
            :argtypes     []
            :returns      "int"
            :modifiers    "#{:public}"
            :javadoc      (if (= misc/java-api-version 8)
                            "https://docs.oracle.com/javase/8/docs/api/java/lang/StringBuilder.html#capacity--"
                            #"https://docs.oracle.com/en/java/javase/\d+/docs/api/java.base/java/lang/StringBuilder.html#capacity()")}
           (session/message {:op "cider/info"
                             :class "java.lang.StringBuilder"
                             :member "capacity"})))

    (testing "get info on the dot-operator"
      (is+ {:status       #{"done"}
            :name         "."
            :url          "https://clojure.org/java_interop#dot"
            :special-form "true"
            :doc          #"^The instance member form works"
            :forms-str    #"^\(\.instanceMember instance args\*\)\n\(\.instanceMember"}
           (session/message {:op "cider/info" :sym "." :ns "user"})))

    (testing "get info of a clojure non-core file, located in a jar"
      (is+ {:status       #{"done"}
            :name         "resource"
            :resource     "clojure/java/io.clj"
            :ns           "clojure.java.io"
            :arglists-str "[n]\n[n loader]"
            :doc          #"^Returns the URL for a named"
            :file         #"^jar:file:"}
           (session/message {:op "cider/info" :sym "resource" :ns "clojure.java.io"})))

    (testing "nested members"
      (let [response   (session/message {:op "cider/info" :ns (ns-name *ns*) :sym ".toString"})
            candidates (:candidates response)
            individual (:java.lang.Exception candidates)]
        (is+ {:candidates
              {:java.lang.NoSuchFieldException some?
               :java.lang.Package some?
               :java.lang.LinkageError some?
               :java.lang.Exception {:throws []
                                     :member "toString"
                                     :modifiers "#{:public}"}}}
             response)))

    (testing "get protocol info"
      (is+ {:status   #{"done"}
            :name     "junk-protocol-client"
            :file     #"clojure/data.clj$"
            :protocol "#'clojure.data/Diff"
            :ns       "cider.nrepl.middleware.info-test"}
           (session/message {:op "cider/info"
                             :ns "cider.nrepl.middleware.info-test"
                             :sym "junk-protocol-client"})))

    (testing "see also"
      (is+ {:see-also ["clojure.core/map-indexed" "clojure.core/pmap" "clojure.core/amap" "clojure.core/mapcat" "clojure.core/keep" "clojure.core/juxt" "clojure.core/mapv" "clojure.core/reduce" "clojure.core/run!"]}
           (session/message {:op "cider/info" :sym "map" :ns "cider.nrepl.middleware.info-test"}))
      (is+ {:see-also matchers/absent} (session/message {:op "cider/info" :sym "xyz" :ns "cider.nrepl.middleware.info-test"}))
      (is+ {:see-also matchers/absent} (session/message {:op "cider/info" :sym "xyz"}))))

  (testing "info op with the eldoc view"
    (testing "clojure function"
      (is+ {:status #{"done"}
            :ns "clojure.core"
            :name "+"
            :kind "function"
            :arglists [[] ["x"] ["x" "y"] ["x" "y" "&" "more"]]
            :doc string?
            :arglists-str matchers/absent}
           (session/message {:op "cider/info" :sym "+" :ns "user" :view "eldoc"})))

    (testing "special form, without its name in the arglists"
      (is+ {:name "try"
            :kind "special-form"
            :arglists [["expr*" "catch-clause*" "finally-clause?"]]}
           (session/message {:op "cider/info" :sym "try" :ns "user" :view "eldoc"})))

    (testing "variable"
      (is+ {:kind "variable"
            :arglists matchers/absent
            :doc "This is a test var used to check eldoc returned for a variable."}
           (session/message {:op "cider/info" :sym "some-test-var" :ns "cider.test-ns.first-test-ns" :view "eldoc"})))

    (testing "static method, with the types of its arguments"
      (is+ {:class "java.lang.Integer"
            :name "parseInt"
            :kind "static-method"
            ;; Without the sources of the JDK the arguments are named by
            ;; their types, and have no types next to them.
            :arglists (matchers/prefix (if argnames? [["s"] ["s" "radix"]] [["String"] ["String" "int"]]))
            :argtypes (matchers/prefix (if argnames? [["String"] ["String" "int"]] [[""] ["" ""]]))}
           (session/message {:op "cider/info" :sym "Integer/parseInt" :ns "user" :view "eldoc"})))

    (testing "static field"
      (is+ {:class "java.lang.Integer"
            :name "MAX_VALUE"
            :kind "static-field"
            :arglists matchers/absent}
           (session/message {:op "cider/info" :sym "Integer/MAX_VALUE" :ns "user" :view "eldoc"})))

    (testing "method of more than one class"
      (is+ {:classes (matchers/embeds ["java.lang.String"])
            :class matchers/absent
            :name "length"
            :kind "method"
            :arglists [["this"]]}
           (session/message {:op "cider/info" :sym ".length" :ns "user" :view "eldoc"})))

    (testing "class, and its constructors for `Classname.`"
      (is+ {:class "java.lang.String" :name "String" :kind "class"}
           (session/message {:op "cider/info" :sym "String" :ns "user" :view "eldoc"}))
      (is+ {:class "java.lang.String"
            :name "String"
            :kind "constructor"
            :arglists (matchers/prefix (if argnames? [[] ["original"]] [[]]))
            :argtypes (matchers/prefix (if argnames? [[] ["String"]] [[]]))}
           (session/message {:op "cider/info" :sym "String." :ns "user" :view "eldoc"})))

    (testing "no-info for what isn't known"
      (is+ {:status #{"no-info" "done"}}
           (session/message {:op "cider/info" :sym "no-such-thing" :ns "user" :view "eldoc"}))))

  (testing "info op asked for some keys only"
    (testing "var"
      (let [reply (session/message {:op "cider/info" :sym "map" :ns "user" :keys ["ns" "name" "line"]})]
        (is+ {:status #{"done"} :ns "clojure.core" :name "map" :line pos-int?} reply)
        (is (= #{:ns :name :line} (set (keys (dissoc reply :id :session :status)))))))

    (testing "keys the reply makes up, like the file url and the arglists string"
      (is+ {:file #"core\.clj$" :arglists-str string? :doc matchers/absent}
           (session/message {:op "cider/info" :sym "map" :ns "user" :keys ["file" "arglists-str"]})))

    (testing "one key, given as a string"
      (is (= #{:name} (-> (session/message {:op "cider/info" :sym "map" :ns "user" :keys "name"})
                          (dissoc :id :session :status) keys set))))

    (testing "class, without its members"
      (is+ {:class "java.lang.String" :members matchers/absent :doc matchers/absent}
           (session/message {:op "cider/info" :sym "String" :ns "user" :keys ["class" "file" "line"]})))

    (testing "member of more than one class: the candidates stay, narrowed down too"
      (let [reply (session/message {:op "cider/info" :sym ".length" :ns "user" :keys ["member" "class"]})]
        (is (seq (:candidates reply)))
        (is (every? #(= #{:member :class} (set (keys %))) (vals (:candidates reply))))))

    (testing "the eldoc view"
      (is (= #{:name :kind} (-> (session/message {:op "cider/info" :sym "+" :ns "user" :view "eldoc" :keys ["name" "kind"]})
                                (dissoc :id :session :status) keys set))))

    (testing "no-info for what isn't known, where no key would be there either way"
      (is+ {:status #{"no-info" "done"}}
           (session/message {:op "cider/info" :sym "no-such-thing" :ns "user" :keys ["name"]}))))

  (testing "eldoc op"
    (testing "clojure function"
      (is+ {:status #{"done"}
            :eldoc  [[] ["x"] ["x" "y"] ["x" "y" "&" "more"]]
            :name   "+"
            :type   "function"
            :class  matchers/absent
            :ns     "clojure.core"}
           (session/message {:op "cider/eldoc" :sym "+" :ns "user"})))

    (testing "clojure special form"
      (is+ {:status #{"done"}
            :eldoc  [["try" "expr*" "catch-clause*" "finally-clause?"]]
            :type   "special-form"}
           (session/message {:op "cider/eldoc" :sym "try" :ns "user"})))

    (testing "clojure dot operator"
      (is+ {:status #{"done"}
            :type   "special-form"}
           (session/message {:op "cider/eldoc" :sym "." :ns "user"})))

    (testing "clojure variable"
      (is+ {:status    #{"done"}
            :docstring "This is a test var used to check eldoc returned for a variable."
            :eldoc     matchers/absent
            :name      "some-test-var"
            :type      "variable"
            :ns        "cider.test-ns.first-test-ns"}
           (session/message {:op "cider/eldoc" :sym "some-test-var" :ns "cider.test-ns.first-test-ns"})))

    (testing "java interop method with multiple classes"
      (let [msg {:op "cider/eldoc" :sym ".length" :ns "cider.nrepl.middleware.info-test"}]

        (testing "Without a `:context` being provided"
          (is+ {:class  (matchers/embeds ["java.lang.String" "java.lang.StringBuffer" "java.lang.CharSequence" "java.lang.StringBuilder"])
                :member "length"
                :type   "function"
                :ns     matchers/absent}
               (session/message msg))

          (is+ {:class  ["java.lang.String"]
                :member "length"
                :type   "function"
                :ns     matchers/absent}
               (session/message (assoc msg :context "(let [v \"\"] \n (__prefix__ v))"))))))

    (when jdk-sources-present?
      (testing "Fragments for java interop method with single class"
        (let [{:keys [doc-fragments doc-first-sentence-fragments doc-block-tags-fragments]
               :as response}
              (session/message {:op "cider/eldoc" :member "sleep" :class "java.lang.Thread"})]
          (testing (pr-str response)

            (doseq [f [doc-fragments doc-first-sentence-fragments doc-block-tags-fragments]]
              (is+ (matchers/prefix [map?]) f))))))

    (testing "java interop method with single class"
      (is+ {:class  ["java.lang.String"]
            :member "startsWith"
            :type   "function"
            :ns     matchers/absent}
           (session/message {:op "cider/eldoc" :sym ".startsWith" :ns "cider.nrepl.middleware.info-test"})))

    (when jdk-sources-present?
      (testing "java method eldoc lookup, internal testing methods"
        (is+ {:eldoc (matchers/embeds [["this"]
                                       ["this" "prim" "things" "generic"]])
              :type   "function"}
             (session/message {:op "cider/eldoc" :sym ".fnWithSameName" :ns "cider.nrepl.middleware.info-test"}))))))

(deftest missing-info-test
  (testing "ensure info returns a no-info packet if symbol not found"
    (is+ {:status #{"no-info" "done"}}
         (session/message {:op "cider/info" :sym "awoeijfxcvb" :ns "user"})))

  (testing "info does not return a no-info packet if ns not found,
but `:sym` is unqualified and resolves to a clojure.core var"
    (is+ {:status #{"done"}}
         (session/message {:op "cider/info" :sym "+" :ns "fakefakefake"})))

  (testing "info does not return a no-info packet if ns not found,
but `:sym` is qualified and resolves to a clojure.core var"
    (is+ {:status #{"done"}}
         (session/message {:op "cider/info" :sym "clojure.core/+" :ns "fakefakefake"})))

  (testing "info does not return a no-info packet if ns not found,
but `:sym` is qualified and resolves to a clojure.string var"
    (is+ {:status #{"done"}}
         (session/message {:op "cider/info" :sym "clojure.string/replace" :ns "fakefakefake"})))

  (testing "ensure info returns a no-info packet if class not found"
    (is+ {:status #{"no-info" "done"}}
         (session/message {:op "cider/info" :class "awoeijfxcvb" :member "toString"})))

  (testing "ensure info returns a no-info packet if member not found"
    (is+ {:status #{"no-info" "done"}}
         (session/message {:op "cider/info" :class "java.lang.Exception" :member "fakefakefake"}))))

(deftest missing-eldoc-test
  (testing "ensure eldoc returns a no-eldoc packet if symbol not found"
    (is+ {:status #{"no-eldoc" "done"}}
         (session/message {:op "cider/eldoc" :sym "awoeijfxcvb" :ns "user"})))

  (testing "eldoc does not return a no-eldoc packet if ns not found,
but `:sym` is unqualified and resolves to a clojure.core var"
    (is+ {:status #{"done"}}
         (session/message {:op "cider/eldoc" :sym "+" :ns "fakefakefake"})))

  (testing "eldoc does not return a no-eldoc packet if ns not found,
but `:sym` is qualified and resolves to a clojure.core var"
    (is+ {:status #{"done"}}
         (session/message {:op "cider/eldoc" :sym "clojure.core/+" :ns "fakefakefake"})))

  (testing "eldoc does not return a no-eldoc packet if ns not found,
but `:sym` is qualified and resolves to a clojure.string var"
    (is+ {:status #{"done"}}
         (session/message {:op "cider/eldoc" :sym "clojure.string/replace" :ns "fakefakefake"})))

  (testing "ensure eldoc returns a no-eldoc packet if class not found"
    (is+ {:status #{"no-eldoc" "done"}}
         (session/message {:op "cider/eldoc" :class "awoeijfxcvb" :member "toString"})))

  (testing "ensure eldoc returns a no-eldoc packet if member not found"
    (is+ {:status #{"no-eldoc" "done"}}
         (session/message {:op "cider/eldoc" :class "java.lang.Exception" :member "fakefakefake"}))))

(deftest error-handling-test
  (is+ {:status #{"no-info" "done"}} (session/message {:op "cider/info" :class "test"}))
  (is+ {:status #{"no-eldoc" "done"}} (session/message {:op "cider/eldoc" :class "test"}))
  (is+ {:status #{"no-info" "done"}} (session/message {:op "cider/info" :member "test"}))
  (is+ {:status #{"no-eldoc" "done"}} (session/message {:op "cider/eldoc" :member "test"})))

;;;; eldoc datomic query
(def testing-datomic-query '[:find ?x
                             :in $ ?name
                             :where
                             [?x :person/name ?name]])

(deftest eldoc-datomic-query-test
  (testing "eldoc of inline datomic query"
    (is+ {:inputs '(["$" "%" "?person-id"])}
         (session/message {:op "cider/eldoc-datomic-query"
                           :sym "'[:find ?x :in $ % ?person-id]"
                           :ns "user"})))

  (testing "eldoc of inline datomic query as map"
    (is+ {:inputs '(["$" "%" "?person-id"])}
         (session/message {:op "cider/eldoc-datomic-query"
                           :sym "'{:find [?x] :in [$ % ?person-id]}"
                           :ns "user"})))

  (testing "eldoc of datomic query defined as symbol"
    (is+ {:inputs '(["$" "?name"])}
         (session/message {:op "cider/eldoc-datomic-query"
                           :sym "testing-datomic-query"
                           :ns "cider.nrepl.middleware.info-test"})))

  (testing "eldoc of inline datomic query without :in"
    (is+ {:inputs '(["$"])}
         (session/message {:op "cider/eldoc-datomic-query"
                           :sym "'[:find ?x]"
                           :ns "user"})))

  (testing "eldoc of inline datomic query as map without :in"
    (is+ {:inputs '(["$"])}
         (session/message {:op "cider/eldoc-datomic-query"
                           :sym "'{:find ?x}"
                           :ns "user"})))

  (testing "eldoc of empty datomic query"
    (is+ {:status #{"no-eldoc" "done"}}
         (session/message {:op "cider/eldoc-datomic-query"
                           :sym ""
                           :ns "user"}))))

(deftest deprecated-ops-test
  (testing "Deprecated 'info' op still works"
    (is+ {:status #{"done"}
          :ns     "cider.nrepl.middleware.info-test"
          :name   "testing-function"}
         (session/message {:op "info" :sym "testing-function" :ns "cider.nrepl.middleware.info-test"})))

  (testing "Deprecated 'eldoc' op still works"
    (is+ {:status #{"done"}
          :eldoc  [[] ["x"] ["x" "y"] ["x" "y" "&" "more"]]
          :name   "+"
          :type   "function"
          :ns     "clojure.core"}
         (session/message {:op "eldoc" :sym "+" :ns "user"})))

  (testing "Deprecated 'eldoc-datomic-query' op still works"
    (is+ {:inputs '(["$" "%" "?person-id"])}
         (session/message {:op "eldoc-datomic-query"
                           :sym "'[:find ?x :in $ % ?person-id]"
                           :ns "user"}))))
