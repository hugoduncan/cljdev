(ns cljdev.nrepl-client.interface
  "A small nREPL client. It runs in babashka, which includes bencode."
  (:require [bencode.core :as bencode])
  (:import (java.io BufferedOutputStream PushbackInputStream)
           (java.net InetSocketAddress Socket)))

(defn connect
  "Returns a connection to the nREPL server at port on this computer.
   Throws IOException when there is no server."
  ([port] (connect port 2000))
  ([port timeout-ms]
   (let [socket (Socket.)]
     (.connect socket (InetSocketAddress. "localhost" (int port)) (int timeout-ms))
     {:socket socket
      :in     (PushbackInputStream. (.getInputStream socket))
      :out    (BufferedOutputStream. (.getOutputStream socket))})))

(defn close
  "Closes the connection."
  [{:keys [^Socket socket]}]
  (.close socket))

(defn- text
  [value]
  (if (bytes? value)
    (String. ^bytes value "UTF-8")
    value))

(defn- add-response
  [result response]
  (reduce (fn [result k]
            (if-let [value (text (get response k))]
              (update result (keyword k) str value)
              result))
          (update result :status into (map text) (get response "status"))
          ["value" "out" "err"]))

(defn request
  "Sends message, a map with string keys, and returns the complete result.
   The result contains a :status set and the strings :value, :out and :err
   when the server sent them.
   Throws SocketTimeoutException when the server sends nothing for timeout-ms."
  [{:keys [^Socket socket in ^BufferedOutputStream out]} timeout-ms message]
  (.setSoTimeout socket (int timeout-ms))
  (bencode/write-bencode out message)
  (.flush out)
  (loop [result {:status #{}}]
    (let [result (add-response result (bencode/read-bencode in))]
      (if (contains? (:status result) "done")
        result
        (recur result)))))
