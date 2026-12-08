package com.sjdddd.sojbackend.distributed.strategy.impl;
import com.sjdddd.sojbackend.distributed.model.entity.DistributedJudgeNode;
import com.sjdddd.sojbackend.distributed.strategy.LoadBalanceStrategy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import java.util.*;
@Component("weightedRoundRobinStrategy")
public class WeightedRoundRobinStrategy implements LoadBalanceStrategy {
 @Autowired(required=false) private StringRedisTemplate stringRedisTemplate;
 private final Map<String,Double> current=new HashMap<>();
 public WeightedRoundRobinStrategy(){}
 public WeightedRoundRobinStrategy(StringRedisTemplate redis){stringRedisTemplate=redis;}
 @Override public synchronized DistributedJudgeNode selectNode(List<DistributedJudgeNode> available,String language,Long taskId){
  var nodes=filterHealthyNodes(available);if(nodes.isEmpty())return null;
  var ids=nodes.stream().map(DistributedJudgeNode::getNodeId).toList();current.keySet().retainAll(ids);
  double total=0,best=-Double.MAX_VALUE;DistributedJudgeNode selected=null;
  for(var node:nodes){
   double weight=Math.max(1,node.getWeight()==null?100:node.getWeight());
   if(stringRedisTemplate!=null) try {
    var data=stringRedisTemplate.opsForHash().entries("distributed:node:monitor:"+node.getNodeId());
    double load=(number(data,"cpuUsage")*.5+number(data,"memoryUsage")*.3+number(data,"diskUsage")*.2)/100;
    weight*=Math.max(.01,1-Math.min(1,Math.max(0,load)));
   } catch(RuntimeException ignored){}
   total+=weight;double value=current.getOrDefault(node.getNodeId(),0.0)+weight;current.put(node.getNodeId(),value);
   if(value>best){best=value;selected=node;}
  }
  current.put(selected.getNodeId(),current.get(selected.getNodeId())-total);return selected;
 }
 private double number(Map<Object,Object> data,String key){Object value=data.get(key);double parsed=value==null?0:Double.parseDouble(value.toString());return Double.isFinite(parsed)?parsed:0;}
 @Override public String getStrategyName(){return "weightedRoundRobin";}
 @Override public String getStrategyDescription(){return "平滑加权轮询，按节点权重及实时负载分配任务";}
}
