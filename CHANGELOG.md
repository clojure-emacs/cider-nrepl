# Changelog

<!-- Entries are one line per item and section headings repeat for every release,
     so the line-length and duplicate-heading rules don't fit this file. -->
<!-- markdownlint-disable MD013 MD024 -->

## master (unreleased)

- [#1112](https://github.com/clojure-emacs/cider-nrepl/pull/1112): Test: trim surplus information from passing assertion results.

## 0.66.0-alpha4 (2026-12-23)

- [#1110](https://github.com/clojure-emacs/cider-nrepl/pull/1110): Deprecate `cider/ns-aliases`, which no editor calls anymore.
- [#1110](https://github.com/clojure-emacs/cider-nrepl/pull/1110): Have `cider/info` take `keys`, the names of the keys to return of its reply, so a client that wants only where a symbol is defined doesn't get, say, all the members of a class along with it.
- [#1109](https://github.com/clojure-emacs/cider-nrepl/pull/1109): Bump `orchard` to [0.53.1](https://github.com/clojure-emacs/orchard/blob/v0.53.1/CHANGELOG.md), which leaves the overloads other classes can't use out of what `cider/info` says of a Java member, and has the `eldoc` view skip the `arglists` of a var that aren't lists of arguments, where it threw.
- [#1109](https://github.com/clojure-emacs/cider-nrepl/pull/1109): Deprecate `cider/complete-doc`, in favour of `cider/info`, which has the documentation of a symbol in `doc`.

## 0.66.0-alpha3 (2026-12-22)

- [#1108](https://github.com/clojure-emacs/cider-nrepl/pull/1108): Mark the private vars in the reply of `cider/ns-vars-with-meta` with `private` in their metadata, so a client that asks for them along with the public ones can tell them apart.
- [#1108](https://github.com/clojure-emacs/cider-nrepl/pull/1108): Have `cider/ns-list-vars-by-name` return the names of the vars as a list, in `vars`, next to the printed list it has in `var-list`.
- [#1107](https://github.com/clojure-emacs/cider-nrepl/pull/1107): Deprecate `cider/eldoc`, in favour of `cider/info` with its `view` set to `"eldoc"`, and `cider/eldoc-datomic-query`, which nothing replaces.

## 0.66.0-alpha2 (2026-12-16)

- [#1061](https://github.com/clojure-emacs/cider-nrepl/issues/1061): Keep the requests of `cider/trace-subscribe` and `cider/tap-subscribe` open while the subscription lasts and send their `done` when it ends, where they were `done` right away and sent the events after that; a client that waits for the `done` to read the subscription id has to read it from the first response now.
- [#1105](https://github.com/clojure-emacs/cider-nrepl/pull/1105): Stream what's tapped in a ClojureScript REPL to `cider/tap-subscribe`, whose polling of the runtime was evaluated as Clojure wherever the tap middleware ended up below the ClojureScript REPL's.
- [#1073](https://github.com/clojure-emacs/cider-nrepl/issues/1073): Add the `cider/profile` and `cider/unprofile` ops, which profile and stop profiling a var or a namespace, or with `cider/unprofile` everything, without toggling, and `cider/profile-list`, which lists what's profiled.
- [#1104](https://github.com/clojure-emacs/cider-nrepl/pull/1104): Bump `orchard` to [0.52.0](https://github.com/clojure-emacs/orchard/blob/v0.52.0/CHANGELOG.md), which says what's being profiled.
- [#1060](https://github.com/clojure-emacs/cider-nrepl/issues/1060): Leave `*1`, `*2` and `*3` as they were after a ClojureScript test run, where `*1` ended up holding the run's report.
- [#1085](https://github.com/clojure-emacs/cider-nrepl/issues/1085): Throw at a breakpoint reached after its debugger client disconnected, as one reached before any client started the debugger does, where the evaluation waited forever; a client that starts the debugger meanwhile gets asked instead.
- [#1079](https://github.com/clojure-emacs/cider-nrepl/issues/1079): Report the expected and actual values, and their diffs, for a failing `=` in tests compiled before the first test op too, by loading the `clojure.test` extensions when cider-nrepl loads.
- [#1102](https://github.com/clojure-emacs/cider-nrepl/pull/1102): Have `cider/info` take a `view`, and with `"eldoc"` answer with what an editor shows of the symbol while a call is typed: its `kind`, which tells static members, fields and constructors apart, and its `arglists` as lists of strings, with the `argtypes` of the overloads of a Java method.
- [#1102](https://github.com/clojure-emacs/cider-nrepl/pull/1102): Bump `orchard` to [0.53.0](https://github.com/clojure-emacs/orchard/blob/v0.53.0/CHANGELOG.md), which works that out.

## 0.66.0-alpha1 (2026-12-16)

- [#1101](https://github.com/clojure-emacs/cider-nrepl/pull/1101): Have `cider/test` take a `var-query`, and run the tests of the project when given neither that nor `ns`, so it does what `cider/test-var-query` and `cider/test-all` do; those two are deprecated.
- [#1100](https://github.com/clojure-emacs/cider-nrepl/pull/1100): Bump `orchard` to [0.51.0](https://github.com/clojure-emacs/orchard/blob/v0.51.0/CHANGELOG.md), so the test ops say where each test var that ran is defined, as `locations` in the report.

## 0.65.1 (2026-12-11)

- [#1099](https://github.com/clojure-emacs/cider-nrepl/pull/1099): Stop the evaluation when the debugger is quit, where it went on to the next breakpoint since 0.62.0.

## 0.65.0 (2026-12-11)

- [#1094](https://github.com/clojure-emacs/cider-nrepl/pull/1094): Have `cider/ns-path` find a namespace that isn't on the classpath by the file of its vars, and leave `:path` and `:url` out when it can't find the file, where it returned empty strings.
- [#1076](https://github.com/clojure-emacs/cider-nrepl/issues/1076): Keep a tapped value once however many clients are subscribed, and let the kept values go with the last subscription.
- [#1075](https://github.com/clojure-emacs/cider-nrepl/issues/1075): Keep a tap subscription going after a tapped value that can't be printed, and summarize such a value by its type.
- [#1072](https://github.com/clojure-emacs/cider-nrepl/issues/1072): Show an empty `cider/profile-summary` where it failed until a profiled function had been called.
- [#1074](https://github.com/clojure-emacs/cider-nrepl/issues/1074): Unsubscribe the session in `cider/out-unsubscribe`, which left it subscribed and failed to send its reply.
- [#1082](https://github.com/clojure-emacs/cider-nrepl/issues/1082): Stop describing the `cider/debug-middleware` op, which nothing handled.
- [#1081](https://github.com/clojure-emacs/cider-nrepl/issues/1081): Reply to `cider/get-state`, with the `state` and `done` statuses, where it worked the state out and sent nothing.
- [#1097](https://github.com/clojure-emacs/cider-nrepl/pull/1097): Bump `orchard` to [0.50.0](https://github.com/clojure-emacs/orchard/blob/v0.50.0/CHANGELOG.md) (eldoc reports Java fields as variables, and picked tests run without their namespace's `test-ns-hook`), and remove the deprecated `cider.nrepl.middleware.test/current-report`, which orchard no longer has.
- [#1093](https://github.com/clojure-emacs/cider-nrepl/pull/1093): Have `cider/who-implements` return the methods of a multimethod as `:impls`, with the location of their `defmethod`s.
- [#1095](https://github.com/clojure-emacs/cider-nrepl/pull/1095): Name the namespaces the `cider.clj-reload` ops unloaded and loaded, as `:unloaded` and `:loaded`, and the one that failed to load, as `:error-ns`, where they only said how many.
- [#1095](https://github.com/clojure-emacs/cider-nrepl/pull/1095): Reload what was edited before the first `cider.clj-reload/reload` as well, where clj-reload only noted the changes made after it.
- [#1095](https://github.com/clojure-emacs/cider-nrepl/pull/1095): Unload every loaded namespace of the project in `cider.clj-reload/reload-clear`, for the next reload to load, where it unloaded the changed ones, as a reload does anyway.
- [#1096](https://github.com/clojure-emacs/cider-nrepl/pull/1096): Name the namespaces `cider/refresh` and `cider/refresh-all` unloaded and loaded, as `:unloaded` and `:loaded`, the keys the `cider.clj-reload` ops answer with, so a client reads the same reply from either.
- [#1096](https://github.com/clojure-emacs/cider-nrepl/pull/1096): Keep a `cider/refresh-clear` that arrives while a refresh runs for the next refresh, where the running one dropped it as it finished.
- [#1096](https://github.com/clojure-emacs/cider-nrepl/pull/1096): Add the `cider/reload` op, which reloads with clj-reload or, with `tool` set to `tools.namespace`, with tools.namespace, takes `all` and `clear` as options and answers alike for both, and deprecate the `cider/refresh` and `cider.clj-reload` ops in its favor.
- [#1096](https://github.com/clojure-emacs/cider-nrepl/pull/1096): Take `clear` in the deprecated reload and refresh ops too, which forgets what's loaded and loads it anew in the one request, after the `before` function ran, where a client had to send the clear op first.
- [#1086](https://github.com/clojure-emacs/cider-nrepl/pull/1086): Fix `cider/complete` failing with a bencode error when asked for the `private` or `deprecated` metadata of a candidate that has the flag set, or for any boolean metadata of a ClojureScript var; a flag that is set goes out as the string `"true"` and one that isn't is left out.
- [#1083](https://github.com/clojure-emacs/cider-nrepl/pull/1083): Have `cider/inspect-last-exception` inspect the exception whose stacktrace the client was sent last, be it a test's error, the debugger's, or the error of a failed op or reload, where it inspected the last one `cider/analyze-last-stacktrace` analyzed.
- [#1084](https://github.com/clojure-emacs/cider-nrepl/pull/1084): Run all the tests of a namespace again in `cider/retest` after its fixture threw, minus those its `include` and `exclude` selectors leave out, where it ran nothing and dropped the error.
- [#1080](https://github.com/clojure-emacs/cider-nrepl/pull/1080): Leave the namespaces matching `exclude-regexps` out of `ns-list`, ClojureScript's too, as CIDER asks and `apropos` does, where it only took `filter-regexps`, and take `filter-regexps` in `apropos`, which documented it but ignored it.
- [#1090](https://github.com/clojure-emacs/cider-nrepl/pull/1090): Answer `not-traceable` in `cider/toggle-trace-ns` for a namespace that's never traced, like `clojure.core`, where it answered `traced`.
- [#1092](https://github.com/clojure-emacs/cider-nrepl/pull/1092): Bump `orchard` to [0.49.0](https://github.com/clojure-emacs/orchard/blob/v0.49.0/CHANGELOG.md) (tracing refuses the vars of `clojure.core` and `clojure.string`, only functions get profiled, and `fn-deps` and `fn-refs` cover multimethods).
- [#1087](https://github.com/clojure-emacs/cider-nrepl/issues/1087): Rerun only the tests the run was to run in `cider/retest` after a fixture threw, where it ran every test of the namespace.

## 0.64.1 (2026-11-07)

- [#1077](https://github.com/clojure-emacs/cider-nrepl/pull/1077): Point the aliases and refers of the namespaces a reload leaves alone, like the REPL's, at the namespaces it made anew, where a function added since didn't resolve through them and the alias couldn't be made again.
- [#1078](https://github.com/clojure-emacs/cider-nrepl/pull/1078): Keep the session in its namespace as a reload makes it anew, where it stayed in the old one and a function added since didn't resolve.

## 0.64.0 (2026-10-28)

- [#1071](https://github.com/clojure-emacs/cider-nrepl/pull/1071): Bump `orchard` to [0.48.0](https://github.com/clojure-emacs/orchard/blob/v0.48.0/CHANGELOG.md) (a traced call that throws gets a `throw` trace event, tracing a fn tracing itself calls no longer takes the server down, and a project namespace that doesn't load no longer breaks the namespace query).
- [#1059](https://github.com/clojure-emacs/cider-nrepl/issues/1059): Send what tests print with the test op's responses on nREPL 1.3+, where it went out with the session's previous message, and what they print without a newline at the end at all.
- [#1058](https://github.com/clojure-emacs/cider-nrepl/issues/1058): Run nothing for a test var query naming tests that aren't there, where it ran every test in the namespace, or every loaded one.
- [#1057](https://github.com/clojure-emacs/cider-nrepl/issues/1057): Answer `namespace-not-found` to a test var query for a test whose namespace isn't loaded, and an error to the test ops when anything else goes wrong, where they never answered.
- [#1069](https://github.com/clojure-emacs/cider-nrepl/pull/1069): Inspect ClojureScript expressions on shadow-cljs, where the inspector came below shadow-cljs's middleware and got their plain value.
- [#1054](https://github.com/clojure-emacs/cider-nrepl/issues/1054): Run ClojureScript tests on shadow-cljs reliably, where whether the test middleware came above shadow-cljs's, which its evaluations have to go through, depended on how the stack happened to sort.
- [#1066](https://github.com/clojure-emacs/cider-nrepl/pull/1066): Bump `cljfmt` to [0.16.6](https://github.com/weavejester/cljfmt/blob/master/CHANGELOG.md#0166-2026-09-24).
- [#1065](https://github.com/clojure-emacs/cider-nrepl/pull/1065): Leave the Maven Central mirror the build uses out of the published pom, where 0.64.0-alpha3 listed it.
- [#1053](https://github.com/clojure-emacs/cider-nrepl/issues/1053): Fix the warning loading cider-nrepl gives on Clojure 1.13, which added a `clojure.core/selector`.
- [#1063](https://github.com/clojure-emacs/cider-nrepl/pull/1063): Bump `orchard` to [0.47.0](https://github.com/clojure-emacs/orchard/blob/v0.47.0/CHANGELOG.md) (adds `orchard.ns-form/unused`, and fixes Java doc fragments that split words at entities and lost the type parameters of `{@code}` and `{@link}`).
- [#1063](https://github.com/clojure-emacs/cider-nrepl/pull/1063): Add the `cider/clean-ns` op, returning the libspecs, aliases, referred names and imports an `ns` form doesn't need, going by the code it's given rather than by loading the namespace.
- [#1062](https://github.com/clojure-emacs/cider-nrepl/pull/1062): Bump `orchard` to [0.46.0](https://github.com/clojure-emacs/orchard/blob/v0.46.0/CHANGELOG.md) (adds `orchard.ns-form`).
- [#1062](https://github.com/clojure-emacs/cider-nrepl/pull/1062): Add the `cider/resolve-alias` op, returning the namespaces an alias could stand for, ranked by how often the project's source files require them under it, for both Clojure and ClojureScript.
- [#1056](https://github.com/clojure-emacs/cider-nrepl/pull/1056): Add the `cider/resolve-missing` op, returning the loaded namespaces and the classes that could provide a symbol the namespace can't resolve yet, for both Clojure and ClojureScript.

## 0.63.1 (2026-10-03)

- Bump `compliment` to [0.8.2](https://github.com/alexander-yakushev/compliment/blob/master/CHANGELOG.md#082-2026-10-03).

## 0.63.0 (2026-10-02)

- [#1051](https://github.com/clojure-emacs/cider-nrepl/pull/1051): Bump `orchard` to [0.45.0](https://github.com/clojure-emacs/orchard/blob/v0.45.0/CHANGELOG.md) (adds the `orchard.test` runner, printing honors a custom `print-method` for records and collections, and the inspector gains string analytics).
- [#1051](https://github.com/clojure-emacs/cider-nrepl/pull/1051): Run tests with `orchard.test` and stream their progress as `test-event` messages when `stream` is set; the old runner vars are deprecated aliases, `test-ns` and `test-vars` are gone, and unresolvable fixture results are keyed by `orchard.test/unknown`.
- Bump `compliment` to [0.8.1](https://github.com/alexander-yakushev/compliment/blob/master/CHANGELOG.md#081-2026-07-13).
- [#1041](https://github.com/clojure-emacs/cider-nrepl/pull/1041): Bump `cljfmt` to [0.16.5](https://github.com/weavejester/cljfmt/blob/master/CHANGELOG.md#0165-2026-07-14).
- [#1046](https://github.com/clojure-emacs/cider-nrepl/pull/1046): Bump `suitable` to [0.8.0](https://github.com/clojure-emacs/clj-suitable/blob/master/CHANGELOG.md#080-2026-07-18), which brings fuzzy matching, compliment-style ranking and local-binding completion to ClojureScript.
- [#1050](https://github.com/clojure-emacs/cider-nrepl/pull/1050): Suppress missing Piggieback warning even if Piggieback was explicitly specified.

## 0.62.2 (2026-07-18)

- [#1038](https://github.com/clojure-emacs/cider-nrepl/pull/1038): Fix `enlighten` evaluations being silently ignored on nREPL 1.5+: the debug middleware's eval function shadowed the one the enlighten middleware installs, so code never lit up.
- [#1037](https://github.com/clojure-emacs/cider-nrepl/pull/1037): Drop trace and tap subscriptions whose client connection has died; a stale trace subscription used to break every traced evaluation with a `SocketException` until the server was restarted.

## 0.62.1 (2026-07-15)

- [#1016](https://github.com/clojure-emacs/cider-nrepl/issues/1016): Fix a debugger crash (`Unable to resolve symbol: STATE__`) when `#dbg` is placed on a bare collection literal that closes over a local or a qualified name (e.g. `#dbg [x]`).
- [#1017](https://github.com/clojure-emacs/cider-nrepl/issues/1017): Fix the same `STATE__` error for the `#light` enlighten reader.
- [#1020](https://github.com/clojure-emacs/cider-nrepl/issues/1020): Fix a test-reporter crash (`no conversion to symbol`) when a test is interrupted (or otherwise throws outside both an `is` assertion and a fixture); the escaped exception is now reported as an error instead.
- [#750](https://github.com/clojure-emacs/cider-nrepl/issues/750): A form too large to instrument for debugging no longer fails with a raw `Method code too large!` compiler error. It's first retried without local capture (with a warning; breakpoints still work), and if it still won't fit, cider-nrepl reports a clear error and leaves it unevaluated rather than silently evaluating it without instrumentation.
- [#1022](https://github.com/clojure-emacs/cider-nrepl/issues/1022): Fix a debugger instrumentation crash (`Symbol cannot be cast to Keyword`) when a function argument is destructured with more than eight explicit key/val pairs.
- [#764](https://github.com/clojure-emacs/cider-nrepl/issues/764): Fix enlighten (and the debugger) corrupting record literals embedded in the code - e.g. compojure's compiled routes - into plain maps, which broke protocol dispatch on them (`No implementation of method ... found for class ... PersistentArrayMap`).
- [#1032](https://github.com/clojure-emacs/cider-nrepl/pull/1032): Fix enlighten (and the debugger) throwing `Unable to resolve symbol: STATE__` on a `defrecord`/`deftype` with inline protocol methods: those bodies compile to real class methods that can't close over the debugger's state, so they are now left uninstrumented (`reify` bodies, which capture their environment, remain instrumentable).

## 0.62.0 (2026-07-08)

- Bump `orchard` to [0.44.0](https://github.com/clojure-emacs/orchard/blob/v0.44.0/CHANGELOG.md) (inspector: the Datafy section is gone, `ARef` contents render fully, and wide columns are truncated in table mode).
- [#1018](https://github.com/clojure-emacs/cider-nrepl/issues/1018): Abort a debug session via nREPL's `interrupt-stop` instead of the deprecated `Thread.stop`, so quitting the debugger keeps working on JDKs where `Thread.stop` was removed (also fixes a `NullPointerException` when the session carries no thread).
- Drop `value` from responses the content-type middleware decorates: the requester opted in to content types and renders the `body` instead, and clients that naively rendered both slots used to show results twice. Responses the middleware leaves alone (unrecognized types, non-fetchable URI schemes) keep their `value` as before.
- Harden the rich-content middleware ([#2825 in CIDER](https://github.com/clojure-emacs/cider/issues/2825)): only `file:`/`http:`/`https:` URIs and URLs are annotated as fetchable content (a `mailto:` URI no longer triggers a slurp attempt), `cider/slurp` reads at most 4MB (configurable via `cider.nrepl.middleware.slurp/*max-content-size*`) with buffered IO and connect/read timeouts instead of an unbounded byte-at-a-time loop, and a failed fetch replies with a plain-text explanation instead of crashing the nREPL handler.
- [#1015](https://github.com/clojure-emacs/cider-nrepl/pull/1015): Document the response keys several ops actually return but didn't list in their descriptor (`cider/info`, `cider/refresh`, the `test` ops, the stacktrace ops, `cider/undef`, `cider/profile-summary`, and others), and fix `cider.clj-reload/reload-all` documenting the wrong return key. Adds a `make descriptor-contract` check that keeps the descriptors honest.
- Simplify the deferred middleware-loading machinery to use `requiring-resolve` (which already serializes the `require` that the old hand-rolled lock guarded), removing the internal `delayed-handlers`, `require-lock`, and `run-deferred-handler` vars. No change in boot time or behavior.
- [#980](https://github.com/clojure-emacs/cider-nrepl/pull/980): Migrate the build from Leiningen to tools.deps (the source-shading of cljfmt/tools.namespace/tools.reader is now driven by mranderson's Leiningen-free `inline-deps` entry point).

## 0.61.0 (2026-06-29)

- [#453](https://github.com/clojure-emacs/cider-nrepl/issues/453): The `cider/format-code` op now accepts a `formatter` argument, the fully-qualified name of a formatting function `[code options] -> code`, so projects can format with zprint (`cider.nrepl.middleware.format/zprint`) instead of the default cljfmt.
- [#903](https://github.com/clojure-emacs/cider-nrepl/issues/903): Back `cider.nrepl.pprint/pprint` with `orchard.pp` instead of `clojure.pprint`, so pretty-printing a lazy sequence no longer interleaves its realization side effects into the result. The previous `clojure.pprint` behavior is still available as `cider.nrepl.pprint/clojure-pprint`.
- [#1010](https://github.com/clojure-emacs/cider-nrepl/pull/1010): The `tap` middleware now works in ClojureScript: a runtime helper buffers values sent to `tap>` and the JVM side polls and streams them (the same approach the cljs test middleware uses for async tests). Streaming only - cljs tapped values aren't inspectable, since the value lives in the JS runtime.
- [#680](https://github.com/clojure-emacs/cider-nrepl/issues/680): The test ops now honor a namespace's `test-ns-hook`, so a namespace whose tests run only through the hook (with no standalone `deftest` vars) is no longer silently skipped.
- [#1007](https://github.com/clojure-emacs/cider-nrepl/pull/1007): Don't crash at startup on an older JDK when a Java-21 ClojureScript (recent closure-compiler) is on the classpath: the ClojureScript load probes now catch `Throwable`, so cider-nrepl falls back to a Clojure-only setup instead of failing to load.
- [#1006](https://github.com/clojure-emacs/cider-nrepl/pull/1006): Add a `tap` middleware: `cider/tap-subscribe` streams a summary of every value sent to `tap>` (retaining recent ones, bounded), `cider/tap-inspect` opens an inspector session on a retained value by index, and `cider/tap-unsubscribe` stops the stream. Clojure-only for now.
- Bump `compliment` to [0.8.0](https://github.com/alexander-yakushev/compliment/blob/0.8.0/CHANGELOG.md) (adds Babashka compatibility).
- [#1003](https://github.com/clojure-emacs/cider-nrepl/pull/1003): Resolve the ClojureScript compiler environment through a provider chain instead of piggieback alone, adding a shadow-cljs provider so the static-analysis ops keep working in a shadow REPL that doesn't load piggieback.
- [#994](https://github.com/clojure-emacs/cider-nrepl/pull/994): Error handling: catch `Throwable` (not just `Exception`) when handling ops, so an op that hits an `Error` (e.g. `StackOverflowError`, `AssertionError`) returns a proper error response instead of hanging the client without a terminal `done`. The stacktrace ops, which reply outside the shared error machinery, got the same guarantee.
- [#993](https://github.com/clojure-emacs/cider-nrepl/pull/993): Fix op descriptor metadata: document `cider/get-state`'s return values (previously rendered blank) and correct the `cider/log-remove-consumer` return key.
- [#992](https://github.com/clojure-emacs/cider-nrepl/pull/992): Bump `cljfmt` to 0.16.4 (from 0.9.2).
- [#955](https://github.com/clojure-emacs/cider-nrepl/issues/955): The `cider/format-code` op now applies the project's `.cljfmt.edn`/`.cljfmt.clj` configuration automatically, with any options passed in the request taking precedence.
- [clojure-emacs/cider#2099](https://github.com/clojure-emacs/cider/issues/2099): Fix ClojureScript macroexpansion of user-defined macros (e.g. those referred via `:refer-macros`), which previously echoed back unexpanded because the compiler env was passed to the analyzer instead of a proper analysis environment.
- [clojure-emacs/cider#2198](https://github.com/clojure-emacs/cider/issues/2198): Clojure-only ops (apropos, xref, trace, profile, refresh, reload, undef, spec) now reply with a `clojure-only` status when a ClojureScript REPL is active, instead of a confusing failure or a JVM-only result.
- [#555](https://github.com/clojure-emacs/cider-nrepl/issues/555): The `test` ops (`cider/test`, `cider/test-var-query`, `cider/test-all`, `cider/retest`) now run ClojureScript tests via `cljs.test` when a ClojureScript REPL is active, returning the same report shape as for Clojure. Asynchronous (`cljs.test/async`) tests are awaited, bounded by an optional `:timeout` (default 30s).

## 0.60.0 (2026-06-24)

- [#986](https://github.com/clojure-emacs/cider-nrepl/pull/986): Add the `cider/type-protocols` op (the protocols a type implements) and the `cider/protocols-with-method` op (the protocols declaring a method of a given name), each returning `:name :file :file-url :line :column` maps (requires `orchard` 0.43.0).
- [#985](https://github.com/clojure-emacs/cider-nrepl/pull/985): Add the `cider/who-implements` op, returning the implementations of a protocol (both `extend`-style and inline `defrecord`/`deftype`, with source locations) or the dispatch values of a multimethod (requires `orchard` 0.43.0).
- [#984](https://github.com/clojure-emacs/cider-nrepl/pull/984): Enlighten now reports the value of every sub-expression as it runs, not just a definition's return value and locals - so the whole computation lights up, much closer to the Light Table feature it was modeled on.
- [#983](https://github.com/clojure-emacs/cider-nrepl/pull/983): Fix enlighten overlay placement when one evaluation spans several top-level forms (e.g. evaluating a region): each form's values are now reported at that form's own line instead of the line where the evaluation started.
- [#982](https://github.com/clojure-emacs/cider-nrepl/pull/982): Add the `cider/trace-subscribe` and `cider/trace-unsubscribe` ops, streaming a structured event for every traced call and return so clients can render trace output in a dedicated buffer instead of the REPL (requires `orchard` 0.43.0).
- [#981](https://github.com/clojure-emacs/cider-nrepl/pull/981): Add the `cider/list-traced` op (listing the currently traced vars and namespaces) and the `cider/untrace-all` op (untracing everything at once).
- [#979](https://github.com/clojure-emacs/cider-nrepl/pull/979): Bump `orchard` to 0.42.0 and adapt to its removal of the inspector analytics hint (the `:display-analytics-hint` inspect option is gone; use the `cider/inspect-display-analytics` op to show analytics on demand).
- [#978](https://github.com/clojure-emacs/cider-nrepl/pull/978): Add the `cider/classify-symbols` op, classifying the given symbols as macros, inline-expandable functions, special forms or plain functions, for both Clojure and ClojureScript.

## 0.59.0 (2026-04-14)

- Bump `nrepl` to [1.7.0](https://github.com/nrepl/nrepl/blob/master/CHANGELOG.md#170-2026-04-14).
- Bump `tools.reader` to 1.6.0.
- Bump `tools.namespace` to 1.5.1.
- Bump `orchard` to [0.41.0](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0410-2026-04-13).
- [#959](https://github.com/clojure-emacs/cider-nrepl/pull/959): Stop shading Compliment and clj-reload.
- [#710](https://github.com/clojure-emacs/cider-nrepl/issues/710): Make namespaced ops (e.g., `cider/complete`) the default and keep the old names as deprecated aliases.
- [#965](https://github.com/clojure-emacs/cider-nrepl/issues/965): Stop losing quotes in matcher-combinators test output.
- [#972](https://github.com/clojure-emacs/cider-nrepl/issues/972): Stop relying on tools.reader functions in our code.
- [#971](https://github.com/clojure-emacs/cider-nrepl/issues/971): Middleware: refactor how piggieback dependencies are established.

## 0.58.0 (2025-10-16)

- Bump `nrepl` to [1.5.0](https://github.com/nrepl/nrepl/blob/master/CHANGELOG.md#150-2025-10-15).
- Bump `orchard` to [0.37.1](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0371-2025-10-14).
- Bump `compliment` to [0.7.1](https://github.com/alexander-yakushev/compliment/blob/master/CHANGELOG.md#071-2025-09-19).
- [#950](https://github.com/clojure-emacs/cider-nrepl/pull/950): Inspect: support tidying qualified keywords.
- [#951](https://github.com/clojure-emacs/cider-nrepl/pull/951): Debug: correctly process #dbg tag during load-file.

## 0.57.0 (2025-06-29)

- Bump `orchard` to [0.36.0](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0360-2025-06-29).

## 0.56.0 (2025-05-29)

- Bump `orchard` to [0.35.0](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0350-2025-05-28).
- [#941](https://github.com/clojure-emacs/cider-nrepl/pull/941): Stop vendoring Fipp dependency.
- [#941](https://github.com/clojure-emacs/cider-nrepl/pull/941): Default to orchard.pp printer when Fipp/Puget/Zprint is selected but not found on classpath.
- [#943](https://github.com/clojure-emacs/cider-nrepl/pull/943): Debug: reduce insrumentation bytecode footprint.

## 0.55.7 (2025-04-29)

- [#939](https://github.com/clojure-emacs/cider-nrepl/pull/939): Tracker: synchronize access to WeakHashMap cache to prevent infinite loops.

## 0.55.6 (2025-04-28)

- Bump `orchard` to [0.34.3](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0343-2025-04-28).

## 0.55.4 (2025-04-26)

- Bump `orchard` to [0.34.2](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0342-2025-04-26).

## 0.55.3 (2025-04-24)

- [#933](https://github.com/clojure-emacs/cider-nrepl/pull/933): Add the `cider-inspector-print-current-value` command to print the current value of the inspector.
- Bump `orchard` to [0.34.1](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0341-2025-04-23).
- [#935](https://github.com/clojure-emacs/cider-nrepl/pull/935): Unify injected print-method implementations with orchard.print.

## 0.55.2 (2025-04-18)

- Bump `orchard` to [0.34.0](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0340-2025-04-18).
- [#934](https://github.com/clojure-emacs/cider-nrepl/pull/934): **BREAKING** — Remove Boot support.
- [#932](https://github.com/clojure-emacs/cider-nrepl/pull/932): Inspector: add pretty-printing support.

## 0.55.1 (2025-04-14)

- [#931](https://github.com/clojure-emacs/cider-nrepl/pull/931): Redesign and optimize track-state middleware.

## 0.55.0 (2025-04-10)

- Bump `orchard` to [0.33.0](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0330-2025-04-08).
- [#929](https://github.com/clojure-emacs/cider-nrepl/pull/929): Migrate profiling middleware to orchard.profile.
- [#930](https://github.com/clojure-emacs/cider-nrepl/pull/930): Stacktrace: add support for directly inspecting ex-data

## 0.54.0 (2025-04-05)

- Bump `orchard` to [0.32.1](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0320-2025-04-05).
- [#925](https://github.com/clojure-emacs/cider-nrepl/pull/925): Stop vendoring Puget dependency.
- [#917](https://github.com/clojure-emacs/cider-nrepl/pull/917): Sort printed maps in test output.
- [#927](https://github.com/clojure-emacs/cider-nrepl/pull/927): Add `inspect-display-analytics` op.
- [#928](https://github.com/clojure-emacs/cider-nrepl/pull/922): Add support for `:table` view-mode in inspector.

## 0.53.2 (2025-03-26)

- [#923](https://github.com/clojure-emacs/cider-nrepl/pull/923): Complete: make sorting order customizable.

## 0.53.1 (2025-03-26)

- Bump `compliment` to [0.7.0](https://github.com/alexander-yakushev/compliment/blob/master/CHANGELOG.md#070-2025-03-25).

## 0.53.0 (2025-03-19)

- Bump `orchard` to [0.31.1](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0311-2025-03-19).
  - Info: recognize printed Java classes/methods and munged Clojure functions in stacktrace outputs.
  - Add dedicated renderers for exceptions in inspector and debugger.
- [#919](https://github.com/clojure-emacs/cider-nrepl/pull/919): Move exception analysis to Orchard.
  - **BREAKING**: Remove `analyze-stacktrace` and `cider/log-analyze-stacktrace` ops.
  - Stop vendoring Haystack dependency.
- [#913](https://github.com/clojure-emacs/cider-nrepl/pull/913): Disable background warmup of `orchard.java` cache.
- [#913](https://github.com/clojure-emacs/cider-nrepl/pull/913): Enable background warmup of Compliment cache.
- [#914](https://github.com/clojure-emacs/cider-nrepl/pull/914): Remove javadoc section from the inspector output.

## 0.52.1 (2025-02-24)

- Bump `orchard` to [0.30.1](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0301-2025-02-24).

## 0.52.0 (2025-01-10)

- Bump `orchard` to [0.30.0](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0300-2025-01-10).
- [#911](https://github.com/clojure-emacs/cider-nrepl/pull/911): Add support for automatically downloading sources JARs in `info` op.

## 0.51.1 (2025-01-03)

- Bump `orchard` to [0.29.1](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0291-2025-01-03).
- [#910](https://github.com/clojure-emacs/cider-nrepl/pull/910): Protect Orchard Java machinery initialization with a try/catch.

## 0.51.0 (2025-01-01)

- Bump `orchard` to [0.29.0](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0290-2024-12-31).
  - **BREAKING**: Drop support for Java sources parsing on JDK8.
  - Rework Java sources discovery.

## 0.50.3 (2024-12-02)

- Bump `orchard` to [0.28.0](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0280-2024-10-31).
- [#885 (partial)](https://github.com/clojure-emacs/cider-nrepl/issues/885): Limited update to `info` op doc (`arglists-str`, `file`, `line`, `column`, `name` and `ns` return keys).

## 0.50.2 (2024-09-03)

- [#900](https://github.com/clojure-emacs/cider-nrepl/pull/900): Fix print middleware interfering with macroexpansion.

## 0.50.1 (2024-08-28)

- Bump `orchard` to [0.27.2](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0272-2024-08-28).

## 0.50.0 (2024-08-28)

- [#893](https://github.com/clojure-emacs/cider-nrepl/pull/893): Replace `clojure.tools.trace` with `orchard.trace`.
- [#894](https://github.com/clojure-emacs/cider-nrepl/pull/894): Delegate actual macroexpansion to "eval" command in middleware.macroexpand.
- Bump `orchard` to [0.27.1](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0271-2024-08-27).
  - BREAKING: Remove special handling of Boot classpath.

## 0.49.3 (2024-08-13)

### Changes

- Bump `compliment` to [0.6.0](https://github.com/alexander-yakushev/compliment/blob/master/CHANGELOG.md#060-2024-08-13).

## 0.49.2 (2024-07-19)

### Changes

- Bump `orchard` to [0.26.2](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0262-2024-07-19)

## 0.49.1 (2024-06-30)

### Changes

- [#883](https://github.com/clojure-emacs/cider-nrepl/pull/883): Reduce minimal Clojure requirement to 1.10.0.

## Bugs fixed

- [CIDER#3684](https://github.com/clojure-emacs/cider/issues/3684): Don't apply indentation inference for `:style/indent nil` metadata.

## 0.49.0 (2024-06-02)

### Changes

- [#877](https://github.com/clojure-emacs/cider-nrepl/pull/877): `inspect-refresh` middleware is now capable of setting all config options that `orchard.inspect` supports.
- [#877](https://github.com/clojure-emacs/cider-nrepl/pull/877): Deprecate all `inspect-set-*` middleware ops.
- [#879](https://github.com/clojure-emacs/cider-nrepl/pull/879), [#880](https://github.com/clojure-emacs/cider-nrepl/pull/880): Add `inspect-toggle-view-mode` op.
- Bump `orchard` to [0.26.1](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0261-2024-06-02)

## 0.48.0 (2024-05-13)

### Changes

- [#868](https://github.com/clojure-emacs/cider-nrepl/pull/868): Drop support for Clojure 1.9.
- Refine `ops-that-can-eval` internals, adapting them to the new `cider.nrepl.middleware.reload` ops.
- Bump `nrepl` to [1.1.1](https://github.com/nrepl/nrepl/blob/master/CHANGELOG.md#111-2024-02-20).
- Bump `compliment` to [0.5.5](https://github.com/alexander-yakushev/compliment/blob/master/CHANGELOG.md#055-2024-05-06).
- Bump `clj-reload` to [0.6.0](https://github.com/tonsky/clj-reload/blob/0.6.0/CHANGELOG.md#060---may-3-2024).
- Bump `tools.trace` to 0.8.0 (no changes in source code).
- Bump `tools.reader` to [1.4.1](https://github.com/clojure/tools.reader/blob/master/CHANGELOG.md).
- Bump `orchard` to [0.25.0](https://github.com/clojure-emacs/orchard/blob/master/CHANGELOG.md#0250-2024-05-03).
  - Bring many improvements to CIDER Inspector (see Orchard CHANGELOG).
- Add `inspect-set-max-nested-depth` op that customizes how many nested levels the Inspector will print before abridging.
- [#826](https://github.com/clojure-emacs/cider-nrepl/pull/826): Remove broken `inspect-get-path` middleware op, return path in every inspector middleware op instead.
- Reduce the print length of values that CIDER debugger produces for overlay.
- [cider#3652](https://github.com/clojure-emacs/cider/issues/3652) `middleware.refresh`: elide a lock for the `"refresh-clear"` op.

## 0.47.1 (2024-03-24)

### Changes

- Bump `orchard` to [0.23.3](https://github.com/clojure-emacs/orchard/blob/v0.23.3/CHANGELOG.md#0233-2024-03-24).

## 0.47.0 (2024-03-10)

### Changes

- Bump `orchard` to [0.23.2](https://github.com/clojure-emacs/orchard/blob/v0.23.2/CHANGELOG.md#0232-2024-03-10).
- Bump `compliment` to [0.5.2](https://github.com/alexander-yakushev/compliment/blob/14329344/CHANGELOG.md#052-2024-03-07).

## Bugs fixed

- [#854](https://github.com/clojure-emacs/cider-nrepl/pull/854): Fix `cider.nrepl.middleware.reload/reload-all`.
- `cider.nrepl.middleware.reload`: support `:before` / `:after` functions.

## 0.46.0 (2024-03-05)

### New features

- [#850](https://github.com/clojure-emacs/cider-nrepl/pull/850): Add [clj-reload](https://github.com/tonsky/clj-reload) functionality by implementing new `cider.clj-reload/reload`, `cider.clj-reload/reload-all`, `cider.clj-reload/reload-clear` ops.
  - These are drop-in replacements for `refresh`, `refresh-all`, `refresh-clear`.

### Changes

- Bump `orchard` to [0.23.0](https://github.com/clojure-emacs/orchard/blob/v0.23.0/CHANGELOG.md#0230-2024-03-03).
- Bump `logjam` to [0.3.0](https://github.com/clojure-emacs/logjam/blob/v0.3.0/CHANGELOG.md#030-2024-03-03).
- [#851](https://github.com/clojure-emacs/cider-nrepl/issues/851): `middleware.info`: offer new `var-meta-allowlist` option.

## Bugs fixed

- [#846](https://github.com/clojure-emacs/cider-nrepl/issues/846): `middleware.debug`: use `resolve` with `&env` to fix debugging in case of a local shadows a var.

## 0.45.0 (2024-01-14)

### Changes

- Bump `orchard` to [0.22.0](https://github.com/clojure-emacs/orchard/blob/v0.22.0/CHANGELOG.md#0220-2024-01-14).
- Bump `logjam` to [0.2.0](https://github.com/clojure-emacs/logjam/blob/v0.2.0/CHANGELOG.md#020-2024-01-04).
- Bump `suitable` to [0.6.2](https://github.com/clojure-emacs/clj-suitable/blob/v0.6.2/CHANGELOG.md#062-2033-01-14).
- Bump `compliment` to [0.5.1](https://github.com/alexander-yakushev/compliment/blob/6119d8/CHANGELOG.md#051-2023-11-30).
- [#842](https://github.com/clojure-emacs/cider-nrepl/issues/842): Initial cache warmup: ensure that no classes' static initializers are run.
- [#840](https://github.com/clojure-emacs/cider-nrepl/pull/840): Drop support for Clojure 1.8.
- Forcibly exit the JVM on older (unsupported) Clojure versions.
  - This can help users and maintainers alike diagnose issues more quickly, avoiding problematic code paths in our middleware, and clients like cider.el.

## 0.44.0 (2023-11-24)

### New features

- Add `inspect-tap-indexed` op.

### Changes

- `middleware.inspect:` warm up Orchard info for a value's class implemented interfaces in advance.
  - Can speed up navigation.

## 0.43.3 (2023-11-11)

### Changes

- Bump `orchard` to [0.20.0](https://github.com/clojure-emacs/orchard/blob/v0.20.0/CHANGELOG.md#0200-2023-11-11).
- Bump `haystack` to [0.3.3](https://github.com/clojure-emacs/haystack/blob/v0.3.3/CHANGELOG.md#033-2023-11-11).
  - Fixes a performance regression.

## 0.43.1 (2023-11-07)

### Changes

- [#828](https://github.com/clojure-emacs/cider-nrepl/issues/828): Warmup Orchard caches for compile-time exceptions in advance.
  - This is similar to a change introduced in 0.43.0, but for compile-time exceptions this time.
- Bump `suitable` to [0.6.1](https://github.com/clojure-emacs/clj-suitable/blob/62785/CHANGELOG.md#061-2023-11-07).

## Bugs fixed

- Make `"inspect-refresh"` op work again.

## 0.43.0 (2023-11-04)

### New features

- [cider#3565](https://github.com/clojure-emacs/cider/issues/3565): Add new [`inspect-last-exception`](https://docs.cider.mx/cider-nrepl/nrepl-api/ops.html#inspect-last-exception) op.
- Inspector: include [`:doc-fragments`](https://docs.cider.mx/cider-nrepl/nrepl-api/ops.html#inspect-push) for all responses which `:value` is a Class, Field or Method.

### Changes

- [#830](https://github.com/clojure-emacs/cider-nrepl/issues/830): Warmup Orchard caches for Java imported classes in advance.
  - Speculatively improves performance for the classes that users are more likely to use in a given project.
- [#828](https://github.com/clojure-emacs/cider-nrepl/issues/828): Warmup Orchard caches for exceptions in advance.
  - This noticeably improves the first-time performance of exception-related ops, e.g. `analyze-last-stacktrace`.
- Bump `orchard` to [0.19.0](https://github.com/clojure-emacs/orchard/blob/v0.19.0/CHANGELOG.md#0190-2023-11-04).

## 0.42.1 (2023-10-31)

- Bump `suitable` to [0.5.1](https://github.com/clojure-emacs/clj-suitable/blob/v0.5.1/CHANGELOG.md#051-2023-10-31).

## 0.42.0 (2023-10-30)

### Changes

- Bump `orchard` to [0.18.0](https://github.com/clojure-emacs/orchard/blob/v0.18.0/CHANGELOG.md#0180-2023-10-30).
- Warmup Orchard (`info`, `complete`, `eldoc`) caches in advance.
  - Restores the first-time performance that had been lost for a few releases.

## 0.41.0 (2023-10-24)

### New features

- `middleware.inspect:` add new `inspect-tap-current-value` op.
- `middleware.inspect:` add new `inspect-previous-sibling`, `inspect-next-sibling` ops.

## 0.40.0 (2023-10-15)

### Changes

- `track-state`: include var info for macros defined for ClojureScript namespaces.
  - e.g. for `foo.cljs`, now var info for any macros contained in `foo.clj` is also included.

## 0.39.1 (2023-10-12)

### Changes

- Bump `compliment` to [0.4.4](https://github.com/alexander-yakushev/compliment/blob/0.4.4/CHANGELOG.md#044-2023-10-10).

## 0.39.0 (2023-10-05)

### Changes

- Bump `orchard` to [0.16.1](https://github.com/clojure-emacs/orchard/blob/v0.16.1/CHANGELOG.md#0161-2023-10-05).
- Bump `haystack` to [0.3.1](https://github.com/clojure-emacs/haystack/blob/v0.3.1/CHANGELOG.md#031-2023-09-29).

### Bugs Fixed

- `info` and `eldoc` ops: fix regression for the special form `..`.

## 0.38.1 (2023-09-21)

- Bump `orchard` to [0.15.1](https://github.com/clojure-emacs/orchard/blob/v0.15.1/CHANGELOG.md#0151-2023-09-21).

## 0.38.0 (2023-09-21)

### Changes

- `info` and `eldoc` ops: also return `:doc-fragments`, `:doc-first-sentence-fragments`, `:doc-first-sentence-fragments` attributes when available.
  - These are explained in <https://github.com/clojure-emacs/orchard/blob/v0.15.0/src-newer-jdks/orchard/java/parser_next.clj#L2-L20>
  - These typically are only available when running a modern JDK through enrich-classpath.
- `info` and `eldoc` ops: accept a Compliment-style `context` parameter that helps infering the Java class of the object being queried.
- Bump `orchard` to [1.5.0](https://github.com/clojure-emacs/orchard/blob/v0.15.0/CHANGELOG.md#0150-2023-09-20).
- Bump `compliment` to [0.4.3](https://github.com/alexander-yakushev/compliment/blob/0.4.3/CHANGELOG.md#043-2023-09-21).

## 0.37.1 (2023-09-08)

### Bugs Fixed

- `middleware.track-state`: handle non-existing .jar files that may be in the classpath.

## 0.37.0 (2023-08-27)

### Changes

- `"ns-path"` op: also include a `:url` attribute in the response.

## 0.36.1 (2023-08-22)

### Changes

- Bump `compliment` to [0.4.1](https://github.com/alexander-yakushev/compliment/blob/master/CHANGELOG.md#041-2023-08-23).

## 0.36.0 (2023-08-21)

### Changes

- Bump `haystack` to [0.2.0](https://github.com/clojure-emacs/haystack/blob/0077b5c49f4aef1c7f89d5430d6dda2f9e7d78d4/CHANGELOG.md#020-2023-08-20).

## 0.35.1 (2023-08-18)

### Changes

- Bump `haystack` to [0.1.0](https://github.com/clojure-emacs/haystack/blob/v0.1.0/CHANGELOG.md#010).

## 0.35.0 (2023-08-09)

### New features

- Make the `track-state` middleware invokeable directly, by requesting the new `"cider/get-state"` op.
  - This makes it possible to access `:changed-namespaces` info on demand, which can be necessary for:
    - non-Piggieback based clojurescript repls
    - re-computing the ns info responding to external (non-nREPL triggered) events.

### Changes

- [#796](https://github.com/clojure-emacs/cider-nrepl/issues/796): `fn-refs` and `fn-deps` middleware: add new `:file-url` field.
  - these are absolute and prefixed by `file:` or `file:jar:`, whenever possible.
- `fn-refs` and `fn-deps` middleware: sort the results by file, line and column.
- Bump `orchard` to [1.4.2](https://github.com/clojure-emacs/orchard/blob/v0.14.2/CHANGELOG.md#0142-2023-08-09).

## 0.34.0 (2023-08-03)

- Bump `orchard` to [1.4.0](https://github.com/clojure-emacs/orchard/blob/v0.14.0/CHANGELOG.md#0140-2023-08-03).

## 0.33.0 (2023-07-31)

### New features

- [#777](https://github.com/clojure-emacs/cider-nrepl/issues/777) `middleware.track-state`: now an inferred `:style/indent` metadata value is included, when adequate.

### Changes

- Bump `suitable` to [0.5.0](https://github.com/clojure-emacs/clj-suitable/blob/v0.5.0/CHANGELOG.md#050-2023-07-28).

### Bugs Fixed

- [CIDER #3385](https://github.com/clojure-emacs/cider/issues/3385): `track-state`: Include `cljs.core` ns info.

## 0.32.0 (2023-07-26)

### New features

- [#773](https://github.com/clojure-emacs/cider-nrepl/pull/773) Add middleware to capture, debug, inspect and view log events emitted by Java logging frameworks.
- [#755](https://github.com/clojure-emacs/cider-nrepl/pull/755) `middleware.test`: now timing information is returned at var and ns level under the `:ms`/`:humanized` keys.
- `middleware.test`: only include `:diff` data when the expected/actual mismatch is deemed diffable.
  - i.e., maps, sets and sequences are diffable, scalar values are not.
- [#709](https://github.com/clojure-emacs/cider-nrepl/pull/709) `middleware.test`: offer fail-fast functionality.

### Changes

- Bump `orchard` to 0.13.0.
- Bump `compliment` to [0.4.0](https://github.com/alexander-yakushev/compliment/blob/0.4.0/CHANGELOG.md#040-2023-07-05).
- The `track-state` middleware now returns accurate metadata for cljs requests.

## 0.31.0 (2023-06-23)

### Changes

- Bump `cljfmt` to 0.9.2.
- Bump `puget` to 1.3.4.
- Bump `compliment` to 0.3.16.
- [#769](https://github.com/clojure-emacs/cider-nrepl/issues/769): Introduce new `#break!` and `#dbg!` reader macros for breaking on exception
- [#772](https://github.com/clojure-emacs/cider-nrepl/issues/772): Improve debugger heuristics on "interesting" breakpoints (Always break on forms tagged with #break, including vectors and maps)
- The `wrap-debug` middleware now adds an optional `:caught-msg` key to the `eval` op response, containing the exception message when caught by the debugger.

## 0.30.0 (2023-01-31)

### New features

- [#766](https://github.com/clojure-emacs/cider-nrepl/issues/766): Complete local bindings for ClojureScript files.

## 0.29.0 (2022-12-05)

### New features

- [#758](https://github.com/clojure-emacs/cider-nrepl/pull/758): Add nREPL op to parse stacktraces into data (`analyze-stacktrace`), rename `stacktrace` op to `analyze-last-stacktrace` and deprecate `stacktrace`.

### Changes

- Bump `puget` to 1.3.3.

## 0.28.7 (2022-10-25)

### Changes

- Bump `orchard` to 0.11.0 (this adds support for Spec 2).

## 0.28.6 (2022-09-19)

### Changes

- Bump `orchard` to version [0.10.0](https://github.com/clojure-emacs/orchard/releases/tag/v0.10.0).
- Bump `compliment` to version [0.3.14](https://github.com/alexander-yakushev/compliment/blob/master/CHANGELOG.md#0314-2022-07-11).
- Bump `fipp` to 0.6.26.
- Bump `cljfmt` to 0.9.0.

## 0.28.5 (2022-06-19)

### Changes

- Bump `compliment` to version [0.3.13](https://github.com/alexander-yakushev/compliment/blob/master/CHANGELOG.md#0313-2022-06-18).

## 0.28.4 (2022-05-18)

### Bugs Fixed

- [#751](https://github.com/clojure-emacs/cider-nrepl/issues/751): Skip unmapping of default imports in `undef-all` op.

### Changes

- Use `tools.namespace`[1.3.0](https://github.com/clojure/tools.namespace/compare/v1.2.0...v1.3.0).

## 0.28.3 (2022-02-22)

### Changes

- Upgrade [Orchard to version 0.9.2](https://github.com/clojure-emacs/orchard/blob/v0.9.2/CHANGELOG.md#092-2022-02-22).

## 0.28.2 (2022-02-01)

Upgrade `tools.trace`.

## 0.28.1 (2022-01-21)

### Changes

- Upgrade [Orchard to version 0.9.1](https://github.com/clojure-emacs/orchard/blob/v0.9.1/CHANGELOG.md#091-2022-01-17).

## 0.28.0 (2022-01-11)

### New features

- [#548](https://github.com/clojure-emacs/cider-nrepl/pull/548): Make the content-type middleware extensible via multimethod.

## Changes

- Upgrade [Orchard to version 0.9](https://github.com/clojure-emacs/orchard/releases/tag/v0.9.0).

## 0.27.4 (2021-12-15)

### Bugs fixed

- [#721](https://github.com/clojure-emacs/cider-nrepl/issues/721): `middleware.macroexpand`: support a corner case for tools.deps.
- [#735](https://github.com/clojure-emacs/cider-nrepl/issues/735): `middleware.test.extensions`: make `:actual` reporting clearer.
- [#737](https://github.com/clojure-emacs/cider-nrepl/pull/737): Fix a regression in `middleware.out` that could result in duplicate output.
- Update `orchard` to 0.8, which addresses a bunch of dynapath-related classloader issues. Navigation to Java sources should work more reliably now.

## 0.27.3 (2021-12-07)

### Bugs fixed

- [#733](https://github.com/clojure-emacs/cider-nrepl/issues/719): `middleware.out`: remove reflection.
- [#719](https://github.com/clojure-emacs/cider-nrepl/issues/719): `middleware.test`: gracefully handle exceptions thrown within fixtures.
- [#722](https://github.com/clojure-emacs/cider-nrepl/issues/722): `middleware.format`: print otherwise non-serializable objects as strings.
- [#708](https://github.com/clojure-emacs/cider-nrepl/issues/708): Upgrade Compliment, improving how autocompletion works in Windows.
- [#713](https://github.com/clojure-emacs/cider-nrepl/pull/713): Fix a regression in test results formatting.

## 0.27.2 (2021-10-03)

### Bugs fixed

- [#716](https://github.com/clojure-emacs/cider-nrepl/issues/716): Fix StackOverflowErrors related to `*out*` handling.

## 0.27.1 (2021-10-02)

### Bugs fixed

- Upgrade `suitable` and `orchard`, bringing in related bugfixes.

## 0.27.0 (2021-09-30)

### New features

- [#698](https://github.com/clojure-emacs/cider-nrepl/pull/698): Add `undef-all` op to undefine all symbols and aliases in namespace.
- Introduce `cider.nrepl.middleware.test/*test-error-handler*` var which you can override with arbitrary functions.

### Bugs fixed

- Make `middleware.stacktrace` detect a given project's common ns prefix even in face of single-segment namespaces such as `user`.

### Changes

- Parallelize `cider.nrepl.middleware.stacktrace/analyze-stacktrace`.
- [#705](https://github.com/clojure-emacs/cider-nrepl/pull/705): Use the session classloader when loading deferred middleware.

## 0.26.0 (2021-04-22)

### New features

- [#694](https://github.com/clojure-emacs/cider-nrepl/pull/694): [Inspector] Configure truncation limits.

### Bugs fixed

- Update `clj-suitable` to version 0.4 and re-enable enhanced completions for `shadow-cljs`.

## 0.25.11 (2021-04-12)

### Bugs Fixed

- [#695](https://github.com/clojure-emacs/cider-nrepl/pull/695): Fix debugger quit for http handler functions.

## 0.25.10 (2021-04-08)

### Bugs Fixed

- Enable `suitable`'s enhanced completions for anything but `shadow-cljs`.

## 0.25.9 (2021-02-13)

### Bugs Fixed

- [cider#2979](https://github.com/clojure-emacs/cider/issues/2979): Convert non-integer numbers to strings.
- Another fix for the dynamic classpath modification (in Orchard 0.6.5).

## 0.25.8 (2021-01-25)

### Bugs Fixed

- Make dynamic classpath modification robust to compiler loader binding (fixed in Orchard 0.6.4).

## 0.25.7 (2021-01-21)

### Bugs Fixed

- [#687](https://github.com/clojure-emacs/cider-nrepl/issues/687): Make sure that the Orchard JDK sources cache is visible in nREPL (the actual fix is in Orchard 0.6.3).

## 0.25.6 (2021-01-04)

### Bugs Fixed

- Fetch ClojureDocs data from updated location (fixed in Orchard 0.6.2).
- Fix compatibility with Java 15 (fixed in Orchard 0.6.2).

## 0.25.5 (2020-11-24)

### Bugs Fixed

- [#684](https://github.com/clojure-emacs/cider-nrepl/pull/684): Fix delayed middleware loading issue.
- [#683](https://github.com/clojure-emacs/cider-nrepl/pull/683): Support custom `print-method`s in test reports.

## 0.25.4 (2020-10-08)

### Changes

- Address reflection warnings in `compliment` and `orchard`.

## 0.25.3 (2020-07-31)

### Bugs fixed

- [#667](https://github.com/clojure-emacs/cider-nrepl/pull/667): Filter non file urls from classpath response.

### Changes

- [#679](https://github.com/clojure-emacs/cider-nrepl/pull/679): Update to use bundled ClojureDocs documents.

## 0.25.2 (2020-06-07)

### Bugs fixed

- Remove workaround for converting column numbers to 0-based indexing. ([Cider issue](https://github.com/clojure-emacs/cider/issues/2852))

## 0.25.1 (2020-06-04)

### Bugs fixed

- Bump Orchard to 0.5.10, as the 0.5.9 was a bad build. ([Orchard issue](https://github.com/clojure-emacs/orchard/issues/91))

## 0.25.0 (2020-05-30)

### New Features

- [#670](https://github.com/clojure-emacs/cider-nrepl/pull/670): Extend `undef` op to work on fully qualified symbols.

### Bugs fixed

- [#666](https://github.com/clojure-emacs/cider-nrepl/pull/666): Add a `nil` `:query` check in apropos's `var-query-map`.
- [#669](https://github.com/clojure-emacs/cider-nrepl/pull/669): Fix NPE and add `isDirectory` check in slurp middleware.
- [#672](https://github.com/clojure-emacs/cider-nrepl/pull/672): Fix debug instrumentation for a dot special form case.

### Changes

- Rename the `symbol` param in the `undef` middleware to `sym`. (the old name is retained for backwards compatibility)
- Rename the `symbol` param in the `complete` middleware to `prefix`. (the old name is retained for backwards compatibility)
- Rename the `symbol` param in all the `info` middleware ops to `sym`. (the old name is retained for backwards compatibility)

## 0.24.0 (2020-02-14)

### Bugs fixed

- [#663](https://github.com/clojure-emacs/cider-nrepl/pull/663): Fix non-recognized `recur` inside `case` in the debugger.
- [#664](https://github.com/clojure-emacs/cider-nrepl/pull/664): Fix continue-all in conditional break.
- [#665](https://github.com/clojure-emacs/cider-nrepl/pull/665): Fix form location in map literals.

### Changes

- [#641](https://github.com/clojure-emacs/cider-nrepl/pull/641): Integrate the new suitable ClojureScript completion.

## 0.23.0 (2019-01-18)

### New Features

- [#613](https://github.com/clojure-emacs/cider-nrepl/pull/613): Change the `:inspect` command to work on the current expression. Add a new command `:inspect-prompt` to inspect an arbitrary value.
- [#654](https://github.com/clojure-emacs/cider-nrepl/pull/654): Change the format of debugger command messages to a set of command names, leaving key mappings up to client implementations.
- [#653](https://github.com/clojure-emacs/cider-nrepl/pull/653): Add `inspect-def-current-value` to inspect middleware.

### Bugs fixed

- [#661](https://github.com/clojure-emacs/cider-nrepl/pull/661): Fix `info` op not to return nil as a value of key.

## 0.22.4 (2019-10-08)

### Changes

- Dynamic cljs completions (via suitable) are only enabled when adding `enhanced-cljs-completion` to cljs message like:

```clojure
{:op "complete"
 :ns "..."
 :prefix "..."
 :enhanced-cljs-completion? t}
```

### Bugs fixed

- [#652](https://github.com/clojure-emacs/cider-nrepl/pull/652): Respect `*print-length*` and `*print-level*` in the debugger.
- Respect nREPL print options in the debugger.
- Fix lockups and exceptions caused by clojuredocs cache download/corruption (fixed in Orchard 0.5.2).

## 0.22.3 (2019-09-11)

### Bugs fixed

- Bump the `orchard` dep to 0.5.1 to address missing specs for var metadata.
- Bump the `suitable` dep to address a NPE.

## 0.22.2 (2019-09-03)

### Bugs fixed

- [#643](https://github.com/clojure-emacs/cider-nrepl/issues/643): Fix ClojureScript completion when using a `node` REPL.

## 0.22.1 (2019-09-01)

### Bugs fixed

- [#642](https://github.com/clojure-emacs/cider-nrepl/pull/642): This fixes calls to suitable when the completion context contains no `__prefix__`.

## 0.22.0 (2019-08-29)

### New features

- [#605](https://github.com/clojure-emacs/cider-nrepl/pull/605): Added a option for filtering vars to the ns-vars middleware.
- Added `xref` middleware providing `fn-deps` and `fn-refs` ops.
- [#628](https://github.com/clojure-emacs/cider-nrepl/pull/628): Added `clojuredocs` middleware providing `clojuredocs-lookup` and `clojuredocs-refresh-cache` ops.
- [#633](https://github.com/clojure-emacs/cider-nrepl/pull/633) Added runtime code completion for ClojureScript via [suitable](https://github.com/rksm/clj-suitable).

### Bugs fixed

- Fix some functions defined with `def` not being properly font locked when using dynamic font locking for ClojureScript.
- [#618](https://github.com/clojure-emacs/cider-nrepl/pull/618): Fix apropos to honor exclude-regexps to filter out namespaces by regex
- [#605](https://github.com/clojure-emacs/cider-nrepl/pull/605): Fix `ns-vars-with-meta` to return public vars.

### Changes

- **(Breaking)** Removed the `cider.nrepl.main` namespace. The functionality in it has been superseded by `nrepl.cmdline`.
- [#615](https://github.com/clojure-emacs/cider-nrepl/pull/615): **(Breaking)** Removed the `cider.tasks/nrepl-server` custom task.

## 0.21.1 (2019-02-15)

### New features

- Add a wrapper function for `zprint`, suitable for using with `nrepl.middleware.print`.

## 0.21.0 (2019-02-11)

### New features

- The `refresh` op is now interruptible.

### Changes

- **(Breaking)** Upgrade to nREPL 0.6.0. This is now the minimum required version.
- **(Breaking)** Upgrade to piggieback 0.4.0. This is now the minimum required version.
- **(Breaking)** Remove `cider.nrepl.middleware.pprint`. All functionality has been replaced by the built-in printing support in nREPL 0.6.0.

## 0.20.0 (2019-01-14)

### New features

- Add print functions compatible with nREPL 0.5 to `cider.nrepl.pprint` namespace.

### Changes

- **(Breaking)** Drop support for nREPL 0.2.x (aka `tools.nrepl`). Now nREPL 0.4+ is required.
- **(Breaking)** Drop support for Piggieback 0.2.x (aka `cemerick.piggieback`).  Now Piggieback 0.3+ is required.
- Deprecated `cider.nrepl.middleware.pprint` if favour of the built-in pprint support in nREPL 0.5.

## 0.19.0 (2019-01-01)

### New features

- [#546](https://github.com/clojure-emacs/cider-nrepl/pull/546): Added support for matcher-combinators to the test middleware.
- [#556](https://github.com/clojure-emacs/cider-nrepl/pull/556): Added configuration option for cljfmt to the format middleware.
- [#558](https://github.com/clojure-emacs/cider-nrepl/pull/558): Added the `ns-aliases` op to the ns middleware.

### Changes

- [#550](https://github.com/clojure-emacs/cider-nrepl/pull/550): Always return test documentation messages as strings.
- [#563](https://github.com/clojure-emacs/cider-nrepl/pull/563): Add :root-ex key to error summary that contains the classname of the root cause.

### Bugs fixed

- [#573](https://github.com/clojure-emacs/cider-nrepl/pull/573): Fix inspector silently doing nothing if eval errored

## 0.18.0 (2018-08-06)

### New features

- [#540](https://github.com/clojure-emacs/cider-nrepl/pull/540): Added support for nREPL 0.4.
- [#532](https://github.com/clojure-emacs/cider-nrepl/pull/532): Added a boot task to start the nREPL server (allows us to run nREPL 0.4 before boot upgrades to it).

### Changes

- Drop "official" support for Java 7 and Clojure 1.7 (although they might still work for a while).
- Extract the `info` related functionality to `orchard`.

### Bugs fixed

- [#535](https://github.com/clojure-emacs/cider-nrepl/pull/535): Check for cemerick/piggieback, before checking for
cider/piggieback.
- [#542](https://github.com/clojure-emacs/cider-nrepl/issues/542): Qualify references to `*out*` and `*err*` in `wrap-out`.

## 0.17.0 (2018-05-07)

### New features

- Extracted part of the nREPL-agnostic functionality to `orchard`.
- Added a profiling middleware.
- Support for orchard var-query in apropos.
- Support for orchard var-query in test, introducing new test-var-query.

### Changes

- Remove support for cljx.
- Remove support for piggieback 0.1.x.
- Add support for piggieback 0.3 or newer (aka `cider/piggieback`).
- Deprecate the `test` and `test-all` ops.
- Deprecated non-test-var filters in the `apropos` middleware.
