(ns cider.nrepl.middleware.reload-test
  (:require
   [cider.nrepl.middleware.reload :as rl]
   [cider.nrepl.test-session :as session]
   [cider.test-helpers :refer :all]
   [clj-reload.core :as reload]
   [clojure.java.io :as io]
   [clojure.test :refer :all]
   [matcher-combinators.matchers :as mc]))

(use-fixtures :each session/session-fixture)

(def ^:private dirs-to-reload
  ;; Limit the scope of what we reload, because (for example) reloading the
  ;; cider.nrepl.middleware.test-session ns causes *session* in that ns to be
  ;; unloaded, which breaks session-fixture, and hence all of the below tests.
  ["test/clj/cider/nrepl/middleware/util"])

(reload/init {:dirs dirs-to-reload})

(deftest reload-op-test
  (testing "reload op works"
    (let [response (session/message {:op "cider.clj-reload/reload"})]
      ;; There is nothing to reload since the files did not change,
      ;; but the message does come from clj-reload.core/reload.
      ;; It's two separate messages, but in (:progress response) they are
      ;; concatenated.
      (is+ {:progress #"Reloading 0 namespaces\.\.\.Reloaded 0 namespaces in \d+ ms"
            :status #{"done" "ok"}}
           response))))

(def ^:private util-test-namespaces
  ["cider.nrepl.middleware.util.cljs-test"
   "cider.nrepl.middleware.util.error-handling-test"
   "cider.nrepl.middleware.util.instrument-test"
   "cider.nrepl.middleware.util.meta-test"])

(deftest reload-all-op-test
  (testing "reload-all op works"
    (is+ {:progress (mc/all-of #"Reloading 4 namespaces"
                               #"Reloaded 4 namespaces in \d+ ms")
          :status #{"done" "ok"}}
         (session/message {:op "cider.clj-reload/reload-all"})))

  (testing "it names the namespaces it unloaded and loaded"
    (is+ {:unloaded (mc/in-any-order util-test-namespaces)
          :loaded (mc/in-any-order util-test-namespaces)}
         (session/message {:op "cider.clj-reload/reload-all"}))))

(defn- with-project
  "Calls f with clj-reload looking at a directory of its own, which has a
  file for each of the namespaces in `sources`, a map of name to source."
  [sources f]
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory
                      "cider-nrepl-reload" (make-array java.nio.file.attribute.FileAttribute 0)))
        file #(io/file dir "cider_nrepl_reload" (str % ".clj"))]
    (try
      (doseq [[ns-name source] sources]
        (io/make-parents (file ns-name))
        (spit (file ns-name) source))
      (reload/init {:dirs [(str dir)]})
      (f file)
      (finally
        (doseq [ns-name (keys sources)]
          (remove-ns (symbol (str "cider-nrepl-reload." ns-name))))
        (run! io/delete-file (reverse (file-seq dir)))
        (reload/init {:dirs dirs-to-reload})))))

(deftest reload-failure-test
  (testing "a namespace that doesn't load is named, after the ones that did"
    (with-project {"fine" "(ns cider-nrepl-reload.fine)"
                   "broken" "(ns cider-nrepl-reload.broken (:require cider-nrepl-reload.fine))\n(throw (ex-info \"doesn't load\" {}))"}
      (fn [_]
        (is+ {:status #{"done" "error"}
              :loaded ["cider-nrepl-reload.fine"]
              :error-ns "cider-nrepl-reload.broken"
              :error some?
              :err #"doesn't load"}
             (session/message {:op "cider.clj-reload/reload-all"}))))))

(deftest look-back-test
  (testing "what was edited before clj-reload was loaded gets reloaded"
    (with-project {"edited" "(ns cider-nrepl-reload.edited)"}
      (fn [file]
        (load-file (str (file "edited")))
        (is+ {:loaded []}
             (session/message {:op "cider.clj-reload/reload"}))
        (#'rl/look-back-to (- (System/currentTimeMillis) 60000))
        (is+ {:loaded ["cider-nrepl-reload.edited"]}
             (session/message {:op "cider.clj-reload/reload"}))))))

(deftest reload-clear-op-test
  (testing "reload-clear unloads what's loaded, changed or not"
    (session/message {:op "cider.clj-reload/reload-all"})
    (is+ {:unloaded (mc/in-any-order util-test-namespaces)
          :loaded mc/absent
          :status #{"done" "ok"}}
         (session/message {:op "cider.clj-reload/reload-clear"}))
    (is (not-any? find-ns (map symbol util-test-namespaces))))

  (testing "and the next reload loads it"
    (is+ {:loaded (mc/in-any-order util-test-namespaces)
          :status #{"done" "ok"}}
         (session/message {:op "cider.clj-reload/reload"}))))

(deftest reload-with-clear-test
  (testing "clear with a reload loads what's loaded anew, changed or not"
    (session/message {:op "cider.clj-reload/reload-all"})
    (is+ {:unloaded (mc/in-any-order util-test-namespaces)
          :loaded (mc/in-any-order util-test-namespaces)
          :status #{"done" "ok"}}
         (session/message {:op "cider.clj-reload/reload" :clear "true"})))

  (testing "after the before function, which a namespace it unloads may have"
    (with-project {"hooks" "(ns cider-nrepl-reload.hooks)\n(defn stop [] (println \"stopped\"))"}
      (fn [file]
        (load-file (str (file "hooks")))
        (is+ {:out "stopped\n"
              :loaded ["cider-nrepl-reload.hooks"]
              :status #{"done" "invoking-before" "invoked-before" "ok"}}
             (session/message {:op "cider.clj-reload/reload"
                               :clear "true"
                               :before "cider-nrepl-reload.hooks/stop"}))))))

(deftest generic-reload-op-test
  (testing "cider/reload reloads with clj-reload when no tool is named"
    (is+ {:progress #"Reloaded 0 namespaces"
          :loaded []
          :status #{"done" "ok"}}
         (session/message {:op "cider/reload"})))

  (testing "all and clear are options of it"
    (is+ {:loaded (mc/in-any-order util-test-namespaces)
          :status #{"done" "ok"}}
         (session/message {:op "cider/reload" :all "true"}))
    (is+ {:loaded (mc/in-any-order util-test-namespaces)
          :status #{"done" "ok"}}
         (session/message {:op "cider/reload" :clear "true"}))
    (is+ {:loaded []}
         (session/message {:op "cider/reload" :clear "false"})))

  (testing "it reloads with tools.namespace when asked to, and answers alike"
    (session/message {:op "cider/refresh" :dirs dirs-to-reload})
    (is+ {:progress mc/absent
          :reloading []
          :loaded []
          :status #{"done" "ok"}}
         (session/message {:op "cider/reload" :tool "tools.namespace" :dirs dirs-to-reload}))
    (let [{:keys [reloading] :as response}
          (session/message {:op "cider/reload" :tool "tools.namespace" :all "true" :dirs dirs-to-reload})]
      (is (seq reloading))
      (is+ {:loaded reloading
            :status #{"done" "ok"}}
           response))
    (is+ {:reloading not-empty
          :status #{"done" "ok"}}
         (session/message {:op "cider/reload" :tool "tools.namespace" :clear "true" :dirs dirs-to-reload})))

  (testing "a tool it doesn't know is an error"
    (is+ {:status #{"done" "error" "unknown-tool"}}
         (session/message {:op "cider/reload" :tool "nrepl-refresh"}))))

(deftest reload-relinks-test
  (testing "aliases in a namespace it doesn't reload point at the one it reloaded"
    (require 'cider.nrepl.middleware.util.meta-test)
    (let [user (create-ns 'cider.nrepl.reload-relinking)]
      (try
        (.addAlias user 'm (the-ns 'cider.nrepl.middleware.util.meta-test))
        (is+ {:status #{"done" "ok"}}
             (session/message {:op "cider.clj-reload/reload-all"}))
        (is (identical? (find-ns 'cider.nrepl.middleware.util.meta-test)
                        (get (ns-aliases user) 'm)))
        (finally
          (remove-ns 'cider.nrepl.reload-relinking))))))

(deftest reload-reenters-test
  (testing "the session is in the namespace it reloaded, not the one before"
    (require 'cider.nrepl.middleware.util.meta-test)
    (session/message {:op "eval" :code "(in-ns 'cider.nrepl.middleware.util.meta-test)"})
    (is+ {:status #{"done" "ok"}}
         (session/message {:op "cider.clj-reload/reload-all"}))
    (is+ {:value ["true"]}
         (session/message {:op "eval"
                           :code "(identical? *ns* (find-ns 'cider.nrepl.middleware.util.meta-test))"}))))
