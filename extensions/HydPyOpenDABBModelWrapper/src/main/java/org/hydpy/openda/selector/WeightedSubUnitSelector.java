/**
 * Copyright (c) 2021 by
 * - Bundesanstalt für Gewässerkunde
 * - Björnsen Beratende Ingenieure GmbH
 * All rights reserved.
 *
 * This file is Free Software under the under the terms of the
 * GNU Lesser General Public License (LGPL >=v3)
 * and comes with ABSOLUTELY NO WARRANTY! Check out the
 * documentation coming with HydPy for details.
 */
package org.hydpy.openda.selector;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Map;

import org.openda.blackbox.interfaces.SelectorInterface;
import org.openda.interfaces.IArray;
import org.openda.interfaces.IVector;
import org.openda.utils.Vector;

/**
 * {@link SelectorInterface} implementation intended to be used in subVector specifications of model.xml.
 * The selector is suited for scenarios where the elements of the source vector need to be combined into a single target vector using a linear transformation. I.e. we assume the source vector to be a
 * 2-dimensional array whereas the resulting target vector will be a 1-dimensional vector, which needs to match the given observation-vector.
 * <br/>
 * The factors of the linear transformation are given via the arguments of the configuration. The resulting value is computed as the sum of all input values, weighted by the given factor. Each factory
 * is defined as the quotient of each given weight and capacity.
 * <br/>
 * The arguments are of the form
 * <li>index_-index-=-weight-</li>
 * <li>capacity_-index-=-capacity-</li>
 * <br/>
 * The number of index_ and capacity_ elements must be equal and refer to the same vector indices.
 *
 * @author Gernot Belger
 */
public class WeightedSubUnitSelector implements SelectorInterface
{
  private class IndexWeight
  {
    private final int m_index;

    private final double m_coefficient;

    public IndexWeight( final int index, final double weight, final double capacity )
    {
      m_index = index;
      m_coefficient = weight / capacity;
    }

    public int index( )
    {
      return m_index;
    }

    public double coefficient( )
    {
      return m_coefficient;
    }
  }

  private static final String ARGUMENT_PREFIX_INDEX = "index_";

  private static final String ARGUMENT_PREFIX_CAPACITY = "capacity_";

  private List<IndexWeight> m_weights;

  private int m_maxIndex;

  @Override
  public void initialize( final File workingDir, final String[] arguments )
  {
    final List<IndexWeight> weights = parseArguments( arguments );

    final IntSummaryStatistics statistics = weights.stream().mapToInt( w -> w.index() ).summaryStatistics();
    final int minIndex = statistics.getMin();
    final int maxIndex = statistics.getMax();

    if( minIndex < 0 )
      throw error( String.format( "indices smaller than 0 are not allowed in arguments: %s", minIndex ) );
    if( maxIndex < minIndex )
      throw error( "unexpected error" ); // should never happen due to construction

    m_weights = weights;
    m_maxIndex = maxIndex;
  }

  private List<IndexWeight> parseArguments( final String[] arguments )
  {
    final Map<Integer, Double> indexToWeight = parseIndexAndValues( arguments, ARGUMENT_PREFIX_INDEX );
    final Map<Integer, Double> indexToCapacity = parseIndexAndValues( arguments, ARGUMENT_PREFIX_CAPACITY );

    /* check consistency */
    if( indexToWeight.size() != indexToCapacity.size() )
      throw error( String.format( "number of index and capacity arguments must be the same." ) );

    final List<IndexWeight> indexWeights = new ArrayList<>();

    for( final Integer index : indexToWeight.keySet() )
    {
      final double weight = indexToWeight.get( index ); // must be present

      final Double capacity = indexToCapacity.get( index ); // needs check
      if( capacity == null )
        throw error( String.format( "no capacity for index %d defined in arguments.", index ) );

      indexWeights.add( new IndexWeight( index, weight, capacity ) );
    }

    // TODO Auto-generated method stub
    return indexWeights;
  }

  private Map<Integer, Double> parseIndexAndValues( final String[] arguments, final String prefix )
  {
    final Map<Integer, Double> values = new HashMap<>();

    for( final String argument : arguments )
    {
      if( argument.startsWith( prefix ) )
      {
        final String[] split = argument.split( "=" );
        if( split.length != 2 )
          throw error( String.format( "argument '%s' must be of form: %s<index>=<value>", argument, prefix ) );

        final int index = parseIndex( split[0], argument, prefix );
        final double value = parseValue( split[1], argument, prefix );
        values.put( index, value );
      }
    }

    return values;
  }

  private int parseIndex( final String token, final String argument, final String prefix )
  {
    try
    {
      return Integer.valueOf( token.substring( prefix.length() ) );
    }
    catch( final NumberFormatException e )
    {
      throw error( String.format( "index part of argument '%s' must be an integer: %s<index>=<value>", argument, prefix ) );
    }
  }

  private double parseValue( final String token, final String argument, final String prefix )
  {
    try
    {
      return Double.valueOf( token );
    }
    catch( final NumberFormatException e )
    {
      throw error( String.format( "index part of argument '%s' must be an integer: %s<index>=<value>", argument, prefix ) );
    }
  }

  private RuntimeException error( final String message )
  {
    final String text = String.format( "%s: %s", getClass().getSimpleName(), message );
    return new RuntimeException( text );
  }

  @Override
  public Object select( final Object inputObject )
  {
    if( !(inputObject instanceof IArray) )
      throw error( String.format( "Unexpected input object for selector: %s", inputObject ) );

    final IArray input = (IArray)inputObject;

    final int[] dimensions = input.getDimensions();
    if( dimensions.length != 2 )
      throw error( "Input must be a 2-dimensional array: %s" + inputObject );

    final int numTimes = dimensions[0];
    final int numTimeseries = dimensions[1];
    if( m_maxIndex >= numTimeseries )
      throw error( "Dimension of input array is smaller than the maximal index of the given weights." );

    final IVector targetValues = new Vector( numTimes );

    final int[] indexMap = new int[m_weights.size()];
    for( int i = 0; i < m_weights.size(); i++ )
      indexMap[i] = m_weights.get( i ).index();

    /* computes values */
    for( int t = 0; t < numTimes; t++ )
    {
      double targetValue = 0d;

      for( int i = 0; i < indexMap.length; i++ )
      {
        final int sourceIndex = indexMap[i];
        final int[] index = { t, sourceIndex };
        final double value = input.getValueAsDouble( index );

        // REMARK: we must allow for nan values, as the content of the exchange item might contain times that have not yet been simulated.
        // The actual times are selected from our response by the caller
        if( !Double.isFinite( value ) )
        {
          /* shortcut for better performance */
          targetValue = Double.NaN;
          break;
        }

        targetValue += value * m_weights.get( i ).coefficient();
      }

      targetValues.setValue( t, targetValue );
    }

    return targetValues;
  }

  @Override
  public Object deselect( final Object selection )
  {
    throw new UnsupportedOperationException();
  }
}