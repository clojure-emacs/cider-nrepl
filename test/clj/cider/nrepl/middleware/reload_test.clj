(ns cider.nrepl.middleware.reload-test
  (:require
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

(deftest reload-failure-test
  (testing "a namespace that doesn't load is named, after the ones that did"
    (let [dir (.toFile (java.nio.file.Files/createTempDirectory
                        "cider-nrepl-reload" (make-array java.nio.file.attribute.FileAttribute 0)))
          file #(io/file dir "cider_nrepl_reload" (str % ".clj"))]
      (try
        (io/make-parents (file "fine"))
        (spit (file "fine") "(ns cider-nrepl-reload.fine)")
        (spit (file "broken") "(ns cider-nrepl-reload.broken (:require cider-nrepl-reload.fine))\n(throw (ex-info \"doesn't load\" {}))")
        (reload/init {:dirs [(str dir)]})
        (is+ {:status #{"done" "error"}
              :loaded ["cider-nrepl-reload.fine"]
              :error-ns "cider-nrepl-reload.broken"
              :error some?
              :err #"doesn't load"}
             (session/message {:op "cider.clj-reload/reload-all"}))
        (finally
          (remove-ns 'cider-nrepl-reload.fine)
          (run! io/delete-file (reverse (file-seq dir)))
          (reload/init {:dirs dirs-to-reload}))))))

(deftest reload-clear-op-test
  (testing "reload-clear op works"
    (is+ {:progress "Reloading 0 namespaces..."
          :status #{"done" "ok"}}
         (session/message {:op "cider.clj-reload/reload-clear"}))))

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
