(ns cider.nrepl.middleware.refresh-test
  (:require
   [cider.nrepl.middleware.refresh :as r]
   [cider.nrepl.middleware.util.reload :as reload-utils]
   [cider.nrepl.test-session :as session]
   [cider.test-helpers :refer :all]
   [clojure.test :refer :all]
   [matcher-combinators.matchers :as mc]))

(use-fixtures :each session/session-fixture)

(def ^:private dirs-to-reload
  ;; Limit the scope of what we reload, because (for example) reloading the
  ;; cider.nrepl.middleware.test-session ns causes *session* in that ns to be
  ;; unloaded, which breaks session-fixture, and hence all of the below tests.
  ["test/clj/cider/nrepl/middleware/util"])

(defn before-fn []
  (println "before-fn invoked"))

(defn- after-fn []
  (println "after-fn invoked"))

(defn- after-fn-optional-arg [& a]
  (when a (throw (IllegalArgumentException. "should not have been called with arg")))
  (println "after with optional argument works"))

(deftest invoking-function-tests
  (testing "invoking named function works"
    (is (#'reload-utils/zero-arity-callable?
         (resolve (symbol "cider.nrepl.middleware.refresh-test" "before-fn"))))))

(deftest refresh-op-test
  (testing "refresh op works"
    (is+ {:reloading some?
          :status #{"done" "ok"}}
         (session/message {:op "cider/refresh"
                           :dirs dirs-to-reload})))

  (testing "nothing to refresh after refreshing"
    (is+ {:reloading []
          :status #{"done" "ok"}}
         (session/message {:op "cider/refresh"
                           :dirs dirs-to-reload}))))

(deftest reloaded-names-test
  (testing "a refresh names what it unloaded and loaded, as clj-reload's ops do"
    (let [{:keys [reloading] :as response} (session/message {:op "cider/refresh-all"
                                                             :dirs dirs-to-reload})]
      (is (seq reloading))
      (is+ {:loaded reloading
            :unloaded (mc/in-any-order reloading)}
           response)))

  (testing "nothing, when nothing changed"
    (is+ {:loaded [] :unloaded []}
         (session/message {:op "cider/refresh"
                           :dirs dirs-to-reload}))))

(deftest refresh-with-clear-test
  (testing "clear with a refresh has it load everything again"
    (session/message {:op "cider/refresh" :dirs dirs-to-reload})
    (is+ {:reloading []}
         (session/message {:op "cider/refresh" :dirs dirs-to-reload}))
    (is+ {:reloading not-empty
          :status #{"done" "ok"}}
         (session/message {:op "cider/refresh" :dirs dirs-to-reload :clear "true"}))))

(defn clearing-fn []
  (reset! r/client-requested-clear? true))

(deftest clear-during-refresh-test
  (testing "a clear asked for while a refresh runs is kept for the next one"
    (try
      (session/message {:op "cider/refresh"
                        :dirs dirs-to-reload
                        :before "cider.nrepl.middleware.refresh-test/clearing-fn"})
      (is (true? @r/client-requested-clear?))
      (is+ {:reloading not-empty}
           (session/message {:op "cider/refresh"
                             :dirs dirs-to-reload}))
      (finally
        (reset! r/client-requested-clear? false)))))

(deftest before-fn-test
  (testing "before fn works"
    (is+ {:reloading some?
          :status #{"done" "invoked-before" "invoking-before" "ok"}
          :out "before-fn invoked\n"}
         (session/message {:op "cider/refresh"
                           :dirs dirs-to-reload
                           :before "cider.nrepl.middleware.refresh-test/before-fn"})))

  (testing "bad before fn results in not resolved response"
    (is+ {:status #{"done" "invoked-not-resolved" "ok" "invoking-before"}}
         (session/message {:op "cider/refresh"
                           :dirs dirs-to-reload
                           :before "non-existent/foo"}))

    (is+ {:status #{"done" "error" "invoking-before"}
          :err some?
          :error some?}
         (session/message {:op "cider/refresh"
                           :dirs dirs-to-reload
                           :before "clojure.core/seq"}))

    (testing "and its exception is the one to inspect"
      (is (seq (:value (session/message {:op "cider/inspect-last-exception" :index 0})))))

    (is+ {:status #{"done" "invoked-not-resolved" "invoking-before" "ok"}}
         (session/message {:op "cider/refresh"
                           :dirs dirs-to-reload
                           :before "java.lang.Thread"}))))

(deftest after-fn-test
  (testing "after fn with zero arity works"
    (is+ {:reloading some?
          :status #{"done" "invoked-after" "invoking-after" "ok"}
          :out "after-fn invoked\n"}
         (session/message {:op "cider/refresh"
                           :dirs dirs-to-reload
                           :after "cider.nrepl.middleware.refresh-test/after-fn"})))

  (testing "after fn with optional arg works"
    (is+ {:reloading some?
          :status #{"done" "invoked-after" "invoking-after" "ok"}
          :out "after with optional argument works\n"}
         (session/message {:op "cider/refresh"
                           :dirs dirs-to-reload
                           :after "cider.nrepl.middleware.refresh-test/after-fn-optional-arg"})))

  (testing "bad after fn results in error"
    (is+ {:status #{"done" "invoked-not-resolved" "invoking-after" "ok"}}
         (session/message {:op "cider/refresh"
                           :dirs dirs-to-reload
                           :after "non-existent/foo"}))

    (is+ {:status #{"done" "error" "invoking-after" "ok"}
          :err some?
          :error some?}
         (session/message {:op "cider/refresh"
                           :dirs dirs-to-reload
                           :after "clojure.core/seq"}))

    (is+ {:status #{"done" "invoked-not-resolved" "invoking-after" "ok"}}
         (session/message {:op "cider/refresh"
                           :dirs dirs-to-reload
                           :after "java.lang.Thread"}))))

(deftest refresh-all-op-test
  (testing "refresh-all op works"
    (is+ {:reloading not-empty
          :status #{"done" "ok"}}
         (session/message {:op "cider/refresh-all"
                           :dirs dirs-to-reload}))))

(deftest refresh-clear-op-test
  (testing "refresh-clear op works"
    (is+ {:status #{"done"}}
         (do (session/message {:op "cider/refresh"
                               :dirs dirs-to-reload})
             (session/message {:op "cider/refresh-clear"}))))

  (testing "refresh op works after refresh clear"
    (is+ {:reloading not-empty
          :status #{"done" "ok"}}
         (session/message {:op "cider/refresh"
                           :dirs dirs-to-reload}))))

(deftest user-refresh-dirs-test
  (testing "returns nil if clojure.tools.namespace isn't loaded"
    (with-redefs [resolve (constantly nil)]
      (is (nil? (#'r/user-refresh-dirs)))))

  ;; The real c.t.n.r is only on the classpath when not running with
  ;; mranderson-inlined deps (i.e. not in full-test CI builds).
  (when (try (require 'clojure.tools.namespace.repl) true
             (catch Exception _ false))
    (testing "honors set-refresh-dirs"
      (let [set-refresh-dirs (resolve 'clojure.tools.namespace.repl/set-refresh-dirs)]
        (set-refresh-dirs "foo" "bar")
        (try
          (is (= ["foo" "bar"] (#'r/user-refresh-dirs)))
          (finally
            (set-refresh-dirs)))))))

(deftest load-disabled-test
  (testing "is false by default"
    (let [ns-name     (gensym "test")
          ns-obj      (create-ns ns-name)]
      (is (false? (#'r/load-disabled? ns-name)))))

  (testing "is true when :c.t.n.r/load false"
    (let [ns-name     (gensym "test")
          ns-obj      (create-ns ns-name)]
      (alter-meta! ns-obj assoc :clojure.tools.namespace.repl/load false)
      (is (true? (#'r/load-disabled? ns-name))))))

(deftest unload-disabled-test
  (testing "is false by default"
    (let [ns-name     (gensym "test")
          ns-obj      (create-ns ns-name)]
      (is (false? (#'r/unload-disabled? ns-name)))))

  (testing "is true when :c.t.n.r/unload false"
    (let [ns-name     (gensym "test")
          ns-obj      (create-ns ns-name)]
      (alter-meta! ns-obj assoc :clojure.tools.namespace.repl/unload false)
      (is (true? (#'r/unload-disabled? ns-name)))))

  (testing "is true when :c.t.n.r/load false (implied)"
    (let [ns-name     (gensym "test")
          ns-obj      (create-ns ns-name)]
      (alter-meta! ns-obj assoc :clojure.tools.namespace.repl/load false)
      (is (true? (#'r/unload-disabled? ns-name))))))

(deftest deprecated-ops-test
  (testing "Deprecated 'refresh' op still works"
    (is+ {:status (mc/embeds #{"done"})}
         (session/message {:op "refresh"
                           :dirs dirs-to-reload})))

  (testing "Deprecated 'refresh-all' op still works"
    (is+ {:reloading not-empty
          :status #{"done" "ok"}}
         (session/message {:op "refresh-all"
                           :dirs dirs-to-reload})))

  (testing "Deprecated 'refresh-clear' op still works"
    (is+ {:status #{"done"}}
         (session/message {:op "refresh-clear"}))))

(deftest relink-test
  (let [user (create-ns 'cider.nrepl.relinking)
        old (create-ns 'cider.nrepl.relinked)
        gone (create-ns 'cider.nrepl.relinked-gone)]
    (try
      (.addAlias user 'r old)
      (.addAlias user 'g gone)
      (.refer user 'kept (intern old 'kept :old))
      (.refer user 'removed (intern old 'removed :removed))
      (.refer user 'hidden (intern old 'hidden :old))
      (.refer user 'renamed (intern old 'original :old))
      (.refer user 'anonymous (clojure.lang.Var/create :anonymous))
      ;; As potemkin's import-vars makes them.
      (alter-meta! (intern user 'imported :imported) assoc :ns old :name 'kept)
      (run! remove-ns '[cider.nrepl.relinked cider.nrepl.relinked-gone])
      (let [fresh (create-ns 'cider.nrepl.relinked)]
        (intern fresh 'kept :new)
        (intern fresh 'original :new)
        (alter-meta! (intern fresh 'hidden :new) assoc :private true)
        (reload-utils/relink)
        (testing "points aliases at the namespace made anew"
          (is (identical? fresh (get (ns-aliases user) 'r))))
        (testing "and refers at its var by the same name, renamed ones too"
          (is (= :new @(ns-resolve user 'kept)))
          (is (= :new @(ns-resolve user 'renamed))))
        (testing "but leaves what has nothing new to point at"
          (is (= :removed @(ns-resolve user 'removed)))
          (is (= :old @(ns-resolve user 'hidden)))
          (is (= :anonymous @(ns-resolve user 'anonymous)))
          (is (identical? gone (get (ns-aliases user) 'g))))
        (testing "and a var whose metadata says it's another's"
          (is (= :imported @(ns-resolve user 'imported)))))
      (finally
        (run! remove-ns '[cider.nrepl.relinking cider.nrepl.relinked cider.nrepl.relinked-gone])))))

(deftest refresh-relinks-test
  (testing "aliases in a namespace it doesn't reload point at the one it reloaded"
    (require 'cider.nrepl.middleware.util.meta-test)
    (let [user (create-ns 'cider.nrepl.refresh-relinking)]
      (try
        (.addAlias user 'm (the-ns 'cider.nrepl.middleware.util.meta-test))
        (is+ {:status #{"done" "ok"}}
             (session/message {:op "cider/refresh-all"
                               :dirs dirs-to-reload}))
        (is (identical? (find-ns 'cider.nrepl.middleware.util.meta-test)
                        (get (ns-aliases user) 'm)))
        (finally
          (remove-ns 'cider.nrepl.refresh-relinking))))))

(deftest refresh-reenters-test
  (testing "the session is in the namespace it reloaded, not the one before"
    (require 'cider.nrepl.middleware.util.meta-test)
    (session/message {:op "eval" :code "(in-ns 'cider.nrepl.middleware.util.meta-test)"})
    (is+ {:status #{"done" "ok"}}
         (session/message {:op "cider/refresh-all"
                           :dirs dirs-to-reload}))
    (is+ {:value ["true"]}
         (session/message {:op "eval"
                           :code "(identical? *ns* (find-ns 'cider.nrepl.middleware.util.meta-test))"}))))
