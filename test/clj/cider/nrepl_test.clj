(ns cider.nrepl-test
  (:require
   [clojure.java.io :as io]
   [clojure.java.shell :as shell]
   [clojure.string :as str]
   [clojure.test :refer [deftest is testing]]
   [nrepl.version]))

(deftest versions-sanity-check
  (is (let [v (System/getenv "CLOJURE_VERSION")]
        (println "Running on Clojure" (clojure-version))
        (or (nil? v) (.startsWith ^String (clojure-version) v))))
  (is (let [v (System/getenv "NREPL_VERSION")
            nver (:version-string nrepl.version/version)]
        (println "Running on nREPL" nver)
        (or (nil? v) (.startsWith ^String nver v)))))

(deftest test-extensions-loaded-at-startup-test
  (testing "the `=` reporting is there before any test op, for a test namespace compiled by then"
    (let [java (str (io/file (System/getProperty "java.home") "bin" "java"))
          {:keys [out err]} (shell/sh java "-cp" (System/getProperty "java.class.path")
                                      "clojure.main" "-e"
                                      "(require 'cider.nrepl 'clojure.test)
                                       (println (contains? (methods clojure.test/assert-expr) '=))")]
      (is (= "true" (last (str/split-lines out))) err))))
