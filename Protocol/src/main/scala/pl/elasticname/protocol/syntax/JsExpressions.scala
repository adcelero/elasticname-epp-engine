package pl.elasticname.protocol.syntax

import play.api.libs.json.{JsLookupResult, JsValue}

object JsExpressions {

  implicit class JsValueSyntax(jsValue:JsValue) {

    def is(node:String):Boolean = (jsValue \ node).get.asOpt[Boolean].getOrElse(false)

    def >(node:String):String = (jsValue \ node).toOption.map(_.as[String]).getOrElse("")
    def ~(node:String):Option[String] = (jsValue \ node).toOption.map(_.as[String])
  }

  implicit class JsLookupResultSyntax(jsLookup:JsLookupResult) {

    def >(node:String):String = (jsLookup \ node).toOption.map(_.as[String]).getOrElse("")
    def ~(node:String):Option[String] = (jsLookup \ node).toOption.map(_.as[String])
  }
}
